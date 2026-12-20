package com.homuhomu833.rbxfps;

import android.os.IBinder;

import java.lang.reflect.Method;

/**
 * Set the ApplicationInfo category hint of packages, as the Play Store does for
 * games it installs. Samsung's game manager (Game Booster) only trusts this
 * "override" category, not the one declared in the manifest.
 *
 * Android only accepts the hint from the package's installer of record, so run
 * `pm set-installer <pkg> com.android.shell` first, then as the shell user:
 *
 *   CLASSPATH=<RbxFPS base.apk> app_process /system/bin com.homuhomu833.rbxfps.CatHint <category> <pkg>...
 *
 * category: 0 = game (ApplicationInfo.CATEGORY_GAME), -1 = undefined (clears it)
 */
public class CatHint {
	public static void main(String[] args) throws Exception {
		if (args.length < 2) {
			System.err.println("usage: CatHint <category> <package>...");
			System.exit(2);
		}
		int category = Integer.parseInt(args[0]);

		Object binder = Class.forName("android.os.ServiceManager")
				.getMethod("getService", String.class)
				.invoke(null, "package");
		Object pm = Class.forName("android.content.pm.IPackageManager$Stub")
				.getMethod("asInterface", IBinder.class)
				.invoke(null, binder);
		Method setHint = pm.getClass().getMethod("setApplicationCategoryHint",
				String.class, int.class, String.class);

		int failures = 0;
		for (int i = 1; i < args.length; i++) {
			try {
				setHint.invoke(pm, args[i], category, "com.android.shell");
				System.out.println(args[i] + ": category hint set to " + category);
			} catch (Exception e) {
				Throwable cause = e.getCause() != null ? e.getCause() : e;
				System.err.println(args[i] + ": failed: " + cause);
				failures++;
			}
		}
		System.exit(failures == 0 ? 0 : 1);
	}
}
