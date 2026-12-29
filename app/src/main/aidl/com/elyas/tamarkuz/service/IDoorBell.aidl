package com.elyas.tamarkuz.service;

/** Rung when someone wants into a locked app. Never waited for. */
oneway interface IDoorBell {
    void knock(String pkg, String component);
}
