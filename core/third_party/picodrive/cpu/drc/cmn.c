/*
 * PicoDrive
 * Copyright (C) 2009,2010 notaz
 *
 * This work is licensed under the terms of MAME license.
 * See COPYING file in the top-level directory.
 */
#include <stdio.h>
#include <string.h>

#if !defined(_WIN32) && (defined(__arm__) || defined(__aarch64__))
#include <setjmp.h>
#include <signal.h>
#endif

#include <pico/pico_int.h>
#include "cmn.h"

extern int pico_drc_exec_blocked;

#if defined(__linux__) && (defined(__aarch64__) || defined(__VFP_FP__))
// might be running on a 64k-page kernel
#define PICO_PAGE_ALIGN 65536
#else
#define PICO_PAGE_ALIGN 4096
#endif

#if !defined(__linux__) && !defined(__ANDROID__)
u8 ALIGNED(PICO_PAGE_ALIGN) tcache_default[DRC_TCACHE_SIZE];
#endif
u8 *tcache;

#if !defined(_WIN32) && (defined(__arm__) || defined(__aarch64__))
static sigjmp_buf s_drc_jmp;
static volatile sig_atomic_t s_drc_in_probe = 0;

static void drc_probe_sig_handler(int sig)
{
  (void)sig;
  if (s_drc_in_probe) {
    s_drc_in_probe = 0;
    siglongjmp(s_drc_jmp, 1);
  }
}
#endif

void drc_cmn_init(void)
{
  int ret;

  if (pico_drc_exec_blocked) {
    tcache = NULL;
    PicoIn.opt &= ~POPT_EN_DRC;
    return;
  }

  tcache = plat_mem_get_for_drc(DRC_TCACHE_SIZE);
#if !defined(__linux__) && !defined(__ANDROID__)
  if (tcache == NULL)
    tcache = tcache_default;
#endif
  if (tcache == NULL) {
    elprintf(EL_STATUS, "drc_cmn_init: mmap allocation failed, falling back to interpreter");
    pico_drc_exec_blocked = 1;
    PicoIn.opt &= ~POPT_EN_DRC;
    return;
  }

  ret = plat_drc_jit_set_exec(tcache, DRC_TCACHE_SIZE);
  // C code (code generation) runs with tcache writable
  plat_drc_jit_protect(1);

  elprintf(EL_STATUS, "drc_cmn_init: %p, %zd bytes: %d",
    tcache, DRC_TCACHE_SIZE, ret);

#if !defined(_WIN32) && (defined(__arm__) || defined(__aarch64__))
  if (PicoIn.opt & POPT_EN_DRC)
  {
    static int test_done;
    if (!test_done)
    {
      u32 *test_out = (u32 *)tcache;
      int (*testfunc)(void) = (int (*)(void))tcache;
      struct sigaction sa, old_segv, old_ill;
      int test_ok = 0;

      elprintf(EL_STATUS, "testing if we can run recompiled code..");
#ifdef __aarch64__
      *test_out++ = 0x52801ba0u; // mov w0, #0xdd
      *test_out++ = 0xd65f03c0u; // ret
#else
      *test_out++ = 0xe3a000ddu; // mov r0, #0xdd
      *test_out++ = 0xe12fff1eu; // bx lr
#endif
      cache_flush_d_inval_i(tcache, test_out);

      // W^X: switch tcache to PROT_READ|PROT_EXEC before running probe
      plat_drc_jit_protect(0);

      memset(&sa, 0, sizeof(sa));
      sa.sa_handler = drc_probe_sig_handler;
      sigemptyset(&sa.sa_mask);
      sigaction(SIGSEGV, &sa, &old_segv);
      sigaction(SIGILL, &sa, &old_ill);

      s_drc_in_probe = 1;
      if (sigsetjmp(s_drc_jmp, 1) == 0) {
        ret = testfunc();
        test_ok = (ret == 0xdd);
      } else {
        ret = -1;
        test_ok = 0;
      }
      s_drc_in_probe = 0;

      sigaction(SIGSEGV, &old_segv, NULL);
      sigaction(SIGILL, &old_ill, NULL);

      // Switch back to writable for sh2_generate_utils()
      plat_drc_jit_protect(1);

      elprintf(EL_STATUS, "test %s (ret=%d).", test_ok ? "passed" : "failed", ret);
      if (!test_ok) {
        pico_drc_exec_blocked = 1;
        PicoIn.opt &= ~POPT_EN_DRC;
      }
      test_done = 1;
    }
  }
#endif
}

void drc_cmn_cleanup(void)
{
}

// vim:shiftwidth=2:expandtab
