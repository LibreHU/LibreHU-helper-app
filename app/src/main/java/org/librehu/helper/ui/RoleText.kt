package org.librehu.helper.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.librehu.helper.device.VendorApps

/** "Role → LibreHU app taking it over" in the user's language. */
@Composable
fun roleText(role: VendorApps.Role): String {
    val by = role.librehuText?.let { stringResource(it) } ?: role.librehu
    return stringResource(role.text) + (by?.let { " → $it" } ?: "")
}
