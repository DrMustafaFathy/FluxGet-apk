package com.fluxget.manager.tabs

import com.fluxget.manager.browser.media.TabAudioState

data class TabPreview(
    val id: String,
    val title: String,
    val url: String,
    val isIncognito: Boolean,
    val profileId: String = "default",
    val audio: TabAudioState? = null,
    val groupId: String? = null,
    val isPinned: Boolean = false
)
