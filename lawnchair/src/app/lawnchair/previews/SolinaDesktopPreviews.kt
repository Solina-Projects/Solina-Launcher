/*
 * Copyright 2026, Solina
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.previews

import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import com.android.launcher3.CellLayout
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState
import com.android.launcher3.R

/**
 * Solina (Supernova borrow batch 9): Desktop Previews.
 *
 * An overlay showing a thumbnail of every home page; tapping a thumbnail jumps
 * to that page. The thumbnails are rendered from the live workspace pages
 * (each [CellLayout] draws itself into a small bitmap), so no parallel page
 * system is needed. Opened from the home long-press menu and from Home
 * settings. The open animation runs only when the `pref_solimaMotion` master
 * switch is on.
 *
 * Written from scratch from the behaviour description only; no code from any
 * other launcher is used here.
 */
object SolinaDesktopPreviews {

    private const val THUMB_WIDTH_DP = 168
    private const val CARD_MARGIN_DP = 8
    private const val ROOT_PADDING_DP = 20
    private const val CORNER_RADIUS_DP = 16
    private const val CURRENT_BORDER_WIDTH_DP = 3

    @JvmStatic
    fun show(launcher: Launcher) {
        val workspace = launcher.workspace
        val pageCount = workspace.pageCount
        if (pageCount < 1 || launcher.isWorkspaceLoading) return

        val context = launcher
        val density = context.resources.displayMetrics.density
        val thumbWidthPx = (THUMB_WIDTH_DP * density).toInt()
        val backgroundColor = resolveThemeColor(context, android.R.attr.colorBackground, Color.DKGRAY)
        val accentColor = resolveThemeColor(context, android.R.attr.colorAccent, 0xFF7C4DFF.toInt())

        val dialog = Dialog(context)
        dialog.setCanceledOnTouchOutside(true)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                (ROOT_PADDING_DP * density).toInt(),
                (ROOT_PADDING_DP * density).toInt(),
                (ROOT_PADDING_DP * density).toInt(),
                (ROOT_PADDING_DP * density).toInt(),
            )
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = (CORNER_RADIUS_DP * density)
                setColor(backgroundColor)
            }
        }

        val title = TextView(context).apply {
            text = context.getString(R.string.solina_desktop_previews)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        root.addView(title)

        val hint = TextView(context).apply {
            text = context.getString(R.string.solina_desktop_previews_hint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, (4 * density).toInt(), 0, (12 * density).toInt())
        }
        root.addView(hint)

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val currentPage = workspace.currentPage
        val pages = (0 until pageCount).mapNotNull { pageIndex ->
            (workspace.getPageAt(pageIndex) as? CellLayout)
                ?.takeIf { it.width > 0 && it.height > 0 }
                ?.let { pageIndex to it }
        }
        fun addCard(position: Int) {
            val (pageIndex, page) = pages.getOrNull(position) ?: return
            val isCurrent = pageIndex == currentPage
            row.addView(
                buildPageCard(context, page, pageIndex, isCurrent, thumbWidthPx, accentColor) {
                    dialog.dismiss()
                    launcher.stateManager.goToState(LauncherState.NORMAL)
                    workspace.snapToPage(pageIndex)
                },
            )
        }

        // Drawing a page is slow, so only the first one is drawn before the dialog opens.
        fun addRemainingCards(position: Int) {
            if (position >= pages.size || !dialog.isShowing) return
            addCard(position)
            row.post { addRemainingCards(position + 1) }
        }
        addCard(0)

        val scroller = HorizontalScrollView(context).apply {
            addView(row)
            isHorizontalScrollBarEnabled = false
        }
        root.addView(
            scroller,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        val closeButton = Button(context).apply {
            text = context.getString(R.string.solina_desktop_previews_close)
            setOnClickListener { dialog.dismiss() }
        }
        val closeParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
            gravity = Gravity.END
            topMargin = (12 * density).toInt()
        }
        val buttons = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        // Reordering, choosing the home page and adding pages all live in the edit mode strip.
        if (!PreferenceManager2.getInstance(context).lockHomeScreen.firstCached()) {
            buttons.addView(
                Button(context).apply {
                    text = context.getString(R.string.edit_home_screen)
                    setOnClickListener {
                        dialog.dismiss()
                        launcher.stateManager.goToState(LauncherState.EDIT_MODE)
                    }
                },
            )
        }
        buttons.addView(closeButton)
        root.addView(buttons, closeParams)

        dialog.setContentView(root)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            setGravity(Gravity.CENTER)
        }

        if (PreferenceManager.getInstance(context).solimaMotion.get()) {
            root.alpha = 0f
            root.scaleX = 0.94f
            root.scaleY = 0.94f
            dialog.show()
            root.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180).start()
        } else {
            dialog.show()
        }
        row.post { addRemainingCards(1) }
    }

    private fun buildPageCard(
        context: Context,
        page: CellLayout,
        pageIndex: Int,
        isCurrent: Boolean,
        thumbWidthPx: Int,
        accentColor: Int,
        onTap: () -> Unit,
    ): LinearLayout {
        val density = context.resources.displayMetrics.density
        val scale = thumbWidthPx.toFloat() / page.width
        val thumbHeightPx = (page.height * scale).toInt()
        val bitmap = Bitmap.createBitmap(thumbWidthPx, thumbHeightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(resolveThemeColor(context, android.R.attr.colorBackground, Color.DKGRAY))
        canvas.scale(scale, scale)
        page.draw(canvas)

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val thumb = ImageView(context).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.FIT_CENTER
            if (isCurrent) {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = (8 * density)
                    setStroke((CURRENT_BORDER_WIDTH_DP * density).toInt(), accentColor)
                }
                setPadding(
                    (CURRENT_BORDER_WIDTH_DP * density).toInt(),
                    (CURRENT_BORDER_WIDTH_DP * density).toInt(),
                    (CURRENT_BORDER_WIDTH_DP * density).toInt(),
                    (CURRENT_BORDER_WIDTH_DP * density).toInt(),
                )
            }
            setOnClickListener { onTap() }
        }
        card.addView(
            thumb,
            ViewGroup.LayoutParams(thumbWidthPx, thumbHeightPx),
        )
        val isHome = pageIndex == (context as? Launcher)?.workspace?.defaultPage
        val labelText = context.getString(R.string.solina_desktop_previews_page, pageIndex + 1) +
            (if (isCurrent) " • ${context.getString(R.string.solina_desktop_previews_current)}" else "") +
            (if (isHome) " • ${context.getString(R.string.edit_mode_page_strip_default)}" else "")
        val label = TextView(context).apply {
            text = labelText
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, (6 * density).toInt(), 0, 0)
            setOnClickListener { onTap() }
        }
        card.addView(label)
        card.setOnClickListener { onTap() }

        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
            marginEnd = (CARD_MARGIN_DP * density).toInt()
        }
        card.layoutParams = params
        return card
    }

    private fun resolveThemeColor(context: Context, attr: Int, fallback: Int): Int {
        val typedValue = TypedValue()
        return if (context.theme.resolveAttribute(attr, typedValue, true)) {
            typedValue.data
        } else {
            fallback
        }
    }
}
