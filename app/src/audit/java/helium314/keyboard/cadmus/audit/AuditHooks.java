// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus.audit;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.StrictMode;
import android.util.Log;

/**
 * Only in the audit build (-Paudit). A provider is the one hook that runs before the application, so
 * the app's own code stays as released. StrictMode reports to logcat (tag StrictMode) and is off unless
 * {@code adb shell setprop log.tag.CadmusStrict DEBUG} was set before the process started.
 */
public final class AuditHooks extends ContentProvider {
    @Override
    public boolean onCreate() {
        if (Log.isLoggable("CadmusStrict", Log.DEBUG)) {
            watch();
            // once more after the application is bound, in case the system set its own policy again
            new Handler(Looper.getMainLooper()).post(AuditHooks::watch);
        }
        return true;
    }

    private static void watch() {
        StrictMode.setThreadPolicy(new StrictMode.ThreadPolicy.Builder()
                .detectDiskReads().detectDiskWrites().detectNetwork().detectCustomSlowCalls()
                .penaltyLog().build());
        StrictMode.setVmPolicy(new StrictMode.VmPolicy.Builder()
                .detectActivityLeaks().detectLeakedClosableObjects().detectLeakedRegistrationObjects()
                .detectLeakedSqlLiteObjects().penaltyLog().build());
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] args) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) {
        return 0;
    }
}
