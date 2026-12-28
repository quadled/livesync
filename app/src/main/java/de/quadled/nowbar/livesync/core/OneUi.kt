package de.quadled.nowbar.livesync.core

import android.os.Build

/** One-UI-Version, z.B. 80500 fuer 8.5. null auf anderen Handys. */
object OneUi {
    val version: Int? = runCatching {
        Build.VERSION::class.java.getField("SEM_PLATFORM_INT").getInt(null) - 90_000
    }.getOrNull()?.takeIf { it > 0 }

    val label: String? = version?.let { "${it / 10_000}.${it / 100 % 100}" }

    /** Vor 8.5 laesst Samsung fremde Apps nur ueber die Entwickleroptionen zu. */
    val needsDeveloperOption: Boolean =
        !SamsungNowBar.enabled && version != null && version < 80_500
}
