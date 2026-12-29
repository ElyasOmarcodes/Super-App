package com.elyas.tamarkuz.service;

import com.elyas.tamarkuz.service.IDoorBell;

interface IDoor {
    /** Guards exactly these apps; each may pass until its moment on the clock of elapsedRealtime. */
    boolean guard(in String[] packages, in long[] openUntil, IDoorBell bell) = 1;

    /** The number under which Shizuku asks a service to end. */
    void destroy() = 16777114;
}
