package com.niutrans.app.network

actual fun currentEpochSeconds(): Long = System.currentTimeMillis() / 1000L
