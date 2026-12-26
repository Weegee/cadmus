// SPDX-License-Identifier: GPL-3.0-only

package helium314.keyboard.latin.utils

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/** Scope for work the keyboard can do without: a failure is logged, it neither crashes the keyboard nor stops later work. */
fun backgroundScope(dispatcher: CoroutineDispatcher) =
    CoroutineScope(SupervisorJob() + dispatcher + CoroutineExceptionHandler { _, e -> Log.e("background", "background work failed", e) })
