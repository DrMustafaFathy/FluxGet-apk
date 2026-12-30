package com.fluxget.manager.profiles

import android.content.Context
import com.fluxget.manager.bookmarks.BookmarkManager
import com.fluxget.manager.downloads.FluxGetDownloadManager
import com.fluxget.manager.history.SearchHistoryManager
import com.fluxget.manager.settings.sitepermissions.SitePermissionManager
import com.fluxget.manager.shortcuts.ShortcutStore
import com.fluxget.manager.tabs.TabSessionManager

object ProfileWiper {

    fun eraseData(context: Context, profileId: String, keepDownloads: Boolean, synchronous: Boolean = false) {
        if (profileId == WebProfiles.DEFAULT_ID) return
        val app = context.applicationContext
        WebProfiles.clearData(profileId)
        WebProfiles.deleteProfileData(profileId)
        if (synchronous) TabSessionManager.removeProfile(app, profileId)
        val work = {
            if (!synchronous) TabSessionManager.removeProfile(app, profileId)
            ShortcutStore.clearProfile(app, profileId)
            BookmarkManager.removeProfile(app, profileId)
            SearchHistoryManager.removeProfile(app, profileId)
            SitePermissionManager.removeProfile(app, profileId)
            if (keepDownloads) FluxGetDownloadManager.reassignProfile(app, profileId)
            else FluxGetDownloadManager.removeProfileDownloads(app, profileId)
        }
        if (synchronous) work() else Thread { work() }.start()
    }

    fun purgeTemporary(context: Context, synchronous: Boolean) {
        ProfileRepository.all(context).filter { it.temporary }.forEach {
            eraseData(context, it.id, keepDownloads = false, synchronous = synchronous)
        }
    }
}
