package app.lawnchair.util

import android.content.Context
import androidx.core.graphics.ColorUtils
import app.lawnchair.icons.shape.IconShape
import app.lawnchair.icons.shape.PathShapeDelegate
import app.lawnchair.preferences.PreferenceManager
import com.android.launcher3.R
import com.android.launcher3.graphics.ShapeDelegate
import com.android.launcher3.graphics.ThemeManager
import com.android.launcher3.model.data.FolderInfo

/**
 * Per-folder color/shape resolution (POCO borrow): a folder may override the
 * global folder color and shape via [FolderInfo.itemColor] / [FolderInfo.itemStyle].
 * 0 always means inherit, so untouched folders render exactly as before. The
 * whole feature is gated by pref_perFolderCustomizationEnabled; turning it off
 * hides the menu entries and makes every folder fall back to the global style
 * (stored values are kept, not erased).
 */
object FolderStyleResolver {

    // Curated shape list; the index (1-based) is what itemStyle bits 0-3 store,
    // so entries must never be reordered or removed, only appended (max 15).
    private val shapes: List<Pair<IconShape, Int>> = listOf(
        IconShape.Circle to R.string.icon_shape_circle,
        IconShape.Squircle to R.string.icon_shape_squircle,
        IconShape.Sammy to R.string.icon_shape_sammy,
        IconShape.RoundedSquare to R.string.icon_shape_rounded_square,
        IconShape.Cupertino to R.string.icon_shape_cupertino,
        IconShape.Arch to R.string.icon_shape_arch,
        IconShape.Flower to R.string.icon_shape_flower,
        IconShape.Heart to R.string.icon_shape_heart,
        IconShape.Square to R.string.icon_shape_square,
        IconShape.Octagon to R.string.icon_shape_octagon,
        IconShape.Teardrop to R.string.icon_shape_teardrop,
        IconShape.Diamond to R.string.icon_shape_diamond,
        IconShape.Egg to R.string.icon_shape_egg,
        IconShape.Leaf to R.string.icon_shape_leaf,
        IconShape.Cloudy to R.string.icon_shape_cloudy,
    )

    private val delegates = arrayOfNulls<ShapeDelegate>(shapes.size + 1)

    @JvmStatic
    fun isEnabled(context: Context): Boolean {
        return PreferenceManager.getInstance(context).perFolderCustomizationEnabled.get()
    }

    @JvmStatic
    fun shapeCount(): Int = shapes.size

    /** Label resource for a 1-based shape index, or 0 when out of range. */
    @JvmStatic
    fun shapeLabelRes(index: Int): Int {
        return shapes.getOrNull(index - 1)?.second ?: 0
    }

    /** Effective shape index for [info]: 0 = inherit the global folder shape. */
    @JvmStatic
    fun shapeIndex(context: Context, info: FolderInfo?): Int {
        if (info == null || !isEnabled(context)) return 0
        val index = info.getStyleShapeIndex()
        return if (index in 1..shapes.size) index else 0
    }

    /** Effective custom color for [info]: 0 = inherit the global folder color. */
    @JvmStatic
    fun customColor(context: Context, info: FolderInfo?): Int {
        if (info == null || !isEnabled(context)) return 0
        return info.itemColor
    }

    @JvmStatic
    fun hasGlassFrame(context: Context, info: FolderInfo?): Boolean {
        return info != null && isEnabled(context) && info.hasGlassFrameStyle()
    }

    /** Closed-folder preview color, honouring the per-folder override. */
    @JvmStatic
    fun resolvePreviewColor(context: Context, info: FolderInfo?): Int {
        val custom = customColor(context, info)
        if (custom == 0) return resolveFolderPreviewColor(context)
        return ColorUtils.setAlphaComponent(custom, getFolderPreviewAlpha(context))
    }

    /** Open-folder background color, honouring the per-folder override. */
    @JvmStatic
    fun resolveBackgroundColor(context: Context, info: FolderInfo?): Int {
        val custom = customColor(context, info)
        return if (custom != 0) custom else resolveFolderBackgroundColor(context)
    }

    /** Shape delegate for [info]: per-folder shape, else the global folder shape. */
    @JvmStatic
    fun resolveShapeDelegate(context: Context, info: FolderInfo?): ShapeDelegate {
        val index = shapeIndex(context, info)
        if (index == 0) return ThemeManager.INSTANCE.get(context).folderShape
        return delegates[index] ?: PathShapeDelegate(shapes[index - 1].first).also {
            delegates[index] = it
        }
    }
}
