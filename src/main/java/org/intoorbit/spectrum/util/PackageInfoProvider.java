package org.intoorbit.spectrum.util;

import android.content.Context;
import android.content.pm.PackageInfo;

public final class PackageInfoProvider {
    private PackageInfoProvider() {
    }

    public static PackageInfo getPackageInfo(Context context) throws Exception {
        return context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
    }
}
