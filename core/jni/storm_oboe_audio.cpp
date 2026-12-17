#ifdef ANDROID

#include <oboe/Oboe.h>
#include "storm_mega_core.h"
#include <algorithm>
#include <atomic>
#include <mutex>
#include <vector>

namespace storm {

class OboeAudioEngine : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
public:
    bool start(StormMegaContext* ctx, int sample_rate = 48000, int latency_ms = 0) {
        std::shared_ptr<oboe::AudioStream> stale;
        {
            std::lock_guard<std::mutex> lock(mu_);
            detach_stream_locked(stale);
        }
        close_detached_stream(stale);

        std::lock_guard<std::mutex> lock(mu_);
        ctx_.store(ctx, std::memory_order_release);
        sample_rate_ = sample_rate;
        latency_ms_ = std::clamp(latency_ms, 0, 200);
        return open_and_start_locked();
    }

    void stop() {
        std::shared_ptr<oboe::AudioStream> stale;
        {
            std::lock_guard<std::mutex> lock(mu_);
            detach_stream_locked(stale);
        }
        close_detached_stream(stale);
    }

    void set_latency_ms(int latency_ms) {
        std::lock_guard<std::mutex> lock(mu_);
        latency_ms_ = std::clamp(latency_ms, 0, 200);
        if (stream_) {
            apply_latency_locked(stream_.get());
        }
    }

    void set_paused(bool paused) {
        paused_.store(paused, std::memory_order_release);
    }

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* stream, void* audioData, int32_t numFrames) override {
        auto* dst = static_cast<int16_t*>(audioData);
        StormMegaContext* ctx = ctx_.load(std::memory_order_acquire);
        if (!running_.load(std::memory_order_acquire) || paused_.load(std::memory_order_acquire) || !ctx) {
            emit_fade_tail_and_zero(dst, 0, numFrames);
            was_underrun_ = true;
            return oboe::DataCallbackResult::Continue;
        }
        int got = storm_mega_read_audio(ctx, dst, numFrames);
        if (got > 0 && was_underrun_) {
            const int32_t fade_in = std::min<int32_t>(got, 64);
            for (int32_t i = 0; i < fade_in; ++i) {
                const float g = static_cast<float>(i + 1) / static_cast<float>(fade_in);
                dst[i * 2 + 0] = static_cast<int16_t>(dst[i * 2 + 0] * g);
                dst[i * 2 + 1] = static_cast<int16_t>(dst[i * 2 + 1] * g);
            }
            was_underrun_ = false;
        }
        if (got > 0) {
            last_out_l_ = dst[(got - 1) * 2];
            last_out_r_ = dst[(got - 1) * 2 + 1];
        }
        if (got < numFrames) {
            emit_fade_tail_and_zero(dst, got, numFrames);
            was_underrun_ = true;
        }
        if (stream) {
            auto avail = stream->getAvailableFrames();
            const int32_t cap = stream->getBufferSizeInFrames();
            if (avail && cap > 0) {
                const float ratio = std::clamp(
                    static_cast<float>(avail.value()) / static_cast<float>(cap),
                    0.0f, 1.0f);
                storm_mega_set_audio_buffer_level(ctx, ratio);
            }
        }
        return oboe::DataCallbackResult::Continue;
    }

    void onErrorAfterClose(oboe::AudioStream* stream, oboe::Result error) override {
        (void)stream;
        (void)error;
        std::lock_guard<std::mutex> lock(mu_);
        if (!running_.load(std::memory_order_acquire) || !ctx_.load(std::memory_order_acquire)) {
            return;
        }
        stream_.reset();
        open_and_start_locked();
    }

private:
    void apply_latency_locked(oboe::AudioStream* s) {
        if (!s || latency_ms_ <= 0) return;
        const int32_t burst = std::max<int32_t>(1, s->getFramesPerBurst());
        const int32_t desired = std::max<int32_t>(
            burst * 2, (sample_rate_ * latency_ms_) / 1000);
        const int32_t max_cap = std::max<int32_t>(burst * 2, s->getBufferCapacityInFrames());
        s->setBufferSizeInFrames(std::clamp(desired, burst * 2, max_cap));
    }

    bool open_and_start_locked() {
        oboe::AudioStreamBuilder builder;
        builder.setDirection(oboe::Direction::Output)
               ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
               ->setSharingMode(oboe::SharingMode::Shared)
               ->setFormat(oboe::AudioFormat::I16)
               ->setChannelCount(oboe::ChannelCount::Stereo)
               ->setSampleRate(sample_rate_)
               ->setDataCallback(this)
               ->setErrorCallback(this);

        oboe::Result res = builder.openStream(stream_);
        if (res != oboe::Result::OK || !stream_) {
            builder.setPerformanceMode(oboe::PerformanceMode::None);
            res = builder.openStream(stream_);
            if (res != oboe::Result::OK || !stream_) return false;
        }
        apply_latency_locked(stream_.get());
        res = stream_->requestStart();
        if (res != oboe::Result::OK) {
            stream_->close();
            stream_.reset();
            return false;
        }
        was_underrun_ = true;
        paused_.store(false, std::memory_order_release);
        running_.store(true, std::memory_order_release);
        return true;
    }

    void detach_stream_locked(std::shared_ptr<oboe::AudioStream>& out_stream) {
        running_.store(false, std::memory_order_release);
        ctx_.store(nullptr, std::memory_order_release);
        out_stream.swap(stream_);
    }

    static void close_detached_stream(std::shared_ptr<oboe::AudioStream>& s) {
        if (s) {
            s->stop();
            s->close();
            s.reset();
        }
    }

    std::mutex mu_;
    std::shared_ptr<oboe::AudioStream> stream_;
    std::atomic<StormMegaContext*> ctx_{nullptr};
    int sample_rate_ = 48000;
    int latency_ms_ = 0;
    std::atomic<bool> running_{false};
    std::atomic<bool> paused_{false};
    int16_t last_out_l_ = 0;
    int16_t last_out_r_ = 0;
    bool was_underrun_ = true;

    void emit_fade_tail_and_zero(int16_t* dst, int32_t offset_frames, int32_t total_frames) {
        const int32_t remain = total_frames - offset_frames;
        if (remain <= 0) return;
        int16_t* out = dst + offset_frames * 2;
        if (last_out_l_ != 0 || last_out_r_ != 0) {
            const int32_t ramp = std::min<int32_t>(remain, 64);
            for (int32_t i = 0; i < ramp; ++i) {
                const float g = static_cast<float>(ramp - 1 - i) / static_cast<float>(ramp);
                out[i * 2 + 0] = static_cast<int16_t>(last_out_l_ * g);
                out[i * 2 + 1] = static_cast<int16_t>(last_out_r_ * g);
            }
            if (remain > ramp) {
                std::fill(out + ramp * 2, out + remain * 2, int16_t(0));
            }
            last_out_l_ = 0;
            last_out_r_ = 0;
        } else {
            std::fill_n(out, remain * 2, int16_t(0));
        }
    }
};

static OboeAudioEngine g_oboe;

bool android_audio_start(StormMegaContext* ctx) { return g_oboe.start(ctx, 48000, 0); }
void android_audio_stop() { g_oboe.stop(); }
void android_audio_pause(bool paused) { g_oboe.set_paused(paused); }
void android_audio_set_latency_ms(int latency_ms) { g_oboe.set_latency_ms(latency_ms); }

} // namespace storm

#endif // ANDROID
