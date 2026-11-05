package com.application.optimizedevacuaid.core

/** Require every tile in the drawn viewport to be current, not placeholders or scaled/expired tiles. */
fun tilesReady(total: Int, upToDate: Int): Boolean = total > 0 && upToDate == total
