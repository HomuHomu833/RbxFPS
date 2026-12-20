package com.homuhomu833.rbxfps

import android.app.Application
import com.google.android.material.color.DynamicColors
import com.topjohnwu.superuser.Shell

class RbxApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Let su see Roblox's data folder (KernelSU/Magisk mount namespace).
        Shell.setDefaultBuilder(Shell.Builder.create().setFlags(Shell.FLAG_MOUNT_MASTER))
        DynamicColors.applyToActivitiesIfAvailable(this)
    }
}
