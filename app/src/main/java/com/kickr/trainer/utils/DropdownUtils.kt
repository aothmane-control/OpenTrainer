/*
 * Copyright (c) 2026 Amine Othmane
 * All rights reserved.
 */

package com.kickr.trainer.utils

import android.content.res.ColorStateList
import android.content.res.Configuration
import android.view.View
import android.view.ViewGroup
import android.widget.Filterable
import android.widget.ListAdapter
import android.widget.TextView
import androidx.core.graphics.toColorInt
import com.google.android.material.color.MaterialColors
import com.google.android.material.shape.MaterialShapeDrawable
import com.google.android.material.textfield.MaterialAutoCompleteTextView

fun MaterialAutoCompleteTextView.setupDropdownStyling() {
    val ctx = context
    val isDark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val surfaceContainerColor = MaterialColors.getColor(
        ctx,
        com.google.android.material.R.attr.colorSurfaceContainer,
        if (isDark) "#211F26".toColorInt() else "#F3EDF7".toColorInt(),
    )
    val background = MaterialShapeDrawable.createWithElevationOverlay(ctx).apply {
        fillColor = ColorStateList.valueOf(surfaceContainerColor)
    }
    setDropDownBackgroundDrawable(background)

    val textColor = MaterialColors.getColor(
        ctx,
        com.google.android.material.R.attr.colorOnSurface,
        if (isDark) "#E6E0E9".toColorInt() else "#1D1B20".toColorInt(),
    )
    val textColorsList = ColorStateList.valueOf(textColor)

    val baseAdapter = adapter
    if ((baseAdapter is ListAdapter) && (baseAdapter is Filterable)) {
        setAdapter(DropdownTextColorAdapter(baseAdapter, baseAdapter, textColorsList))
    }
}

class DropdownTextColorAdapter(
    private val delegate: ListAdapter,
    private val filterable: Filterable,
    private val textColors: ColorStateList,
) : ListAdapter by delegate, Filterable by filterable {
    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = delegate.getView(position, convertView, parent)
        (view as? TextView)?.setTextColor(textColors)
        return view
    }
}
