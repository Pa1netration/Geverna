package com.geverna.studio.engine.canvas

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.geverna.studio.engine.OwnBody
import com.geverna.studio.engine.R
import com.geverna.studio.engine.pose.ReadyPose
import com.geverna.studio.engine.ui.SwitchRow

/**
 * ⭐ "Keep the person's body" under the ready poses ([OwnBody]), on Anima's text to image alone. Nothing until a ready pose is [posed]: it acts on
 * no other picture. ⚠ Switched on with a tool missing, `HarnessViewModel.offerSwitchedOn` offers the download, as for every switch.
 */
@Composable
internal fun KeepBodySwitch(live: Map<String, String>, posed: ReadyPose?, onSetParam: (String, String) -> Unit) {
    if (posed == null) return
    SwitchRow(
        label = stringResource(R.string.cn_keep_body),
        hint = null,
        note = stringResource(R.string.cn_keep_body_hint),
        checked = live[OwnBody.PARAM].equals("true", ignoreCase = true),
        onChange = { onSetParam(OwnBody.PARAM, it.toString()) },
    )
}
