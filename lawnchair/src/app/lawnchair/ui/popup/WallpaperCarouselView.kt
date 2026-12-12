package app.lawnchair.ui.popup

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AttributeSet
import android.util.Log
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import app.lawnchair.data.wallpaper.Wallpaper
import app.lawnchair.data.wallpaper.model.WallpaperViewModel
import app.lawnchair.launcher
import app.lawnchair.util.decodeSampledBitmapFromFile
import app.lawnchair.util.observeOnce
import app.lawnchair.views.component.IconFrame
import com.android.launcher3.R
import com.android.launcher3.util.Themes
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A horizontally scrollable wallpaper picker embedded in the home long-press menu.
 * The selected preview is wider; tapping another preview selects it, and tapping the
 * selected preview applies it as the system wallpaper.
 */
class WallpaperCarouselView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : HorizontalScrollView(context, attrs, defStyleAttr) {

    private val launcher = context.launcher
    private val viewModel = WallpaperViewModel(launcher.application)
    private val track = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private var currentItemIndex = 0
    private var displayedWallpapers: List<Wallpaper> = emptyList()
    private val selectedItemWidth = dp(136)
    private val itemWidth = dp(76)
    private val itemMargin = dp(8)
    private val iconFrame = IconFrame(context).apply {
        setIcon(R.drawable.ic_tick)
        setBackgroundWithRadius(Themes.getColorAccent(context), 100F)
    }
    private val loadingView = ProgressBar(context).apply { isIndeterminate = true }
    private val viewScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    init {
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
        clipToPadding = false
        addView(
            track,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT),
        )
        addView(loadingView)
        observeWallpapers()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun observeWallpapers() {
        viewModel.wallpapers.observeOnce(context as LifecycleOwner) { wallpapers ->
            visibility = if (wallpapers.isEmpty()) GONE else VISIBLE
            loadingView.visibility = if (wallpapers.isEmpty()) GONE else VISIBLE
            if (wallpapers.isNotEmpty()) displayWallpapers(wallpapers)
        }
    }

    private fun displayWallpapers(wallpapers: List<Wallpaper>) {
        displayedWallpapers = wallpapers
        track.removeAllViews()
        wallpapers.forEachIndexed { index, wallpaper ->
            val cardView = createCardView(index, wallpaper)
            track.addView(cardView)
            loadWallpaperImage(wallpaper, cardView, index == currentItemIndex)
        }
        loadingView.visibility = GONE
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createCardView(index: Int, wallpaper: Wallpaper): CardView {
        return CardView(context).apply {
            radius = Themes.getDialogCornerRadius(context) / 2
            useCompatPadding = false
            layoutParams = LinearLayout.LayoutParams(
                if (index == currentItemIndex) selectedItemWidth else itemWidth,
                LayoutParams.MATCH_PARENT,
            ).apply {
                if (index > 0) marginStart = itemMargin
            }
            setOnClickListener {
                if (index != currentItemIndex) {
                    animateWidthTransition(index)
                } else {
                    setWallpaper(wallpaper)
                }
            }
        }
    }

    private fun loadWallpaperImage(wallpaper: Wallpaper, cardView: CardView, isCurrent: Boolean) {
        val reqWidth = cardView.layoutParams?.width ?: itemWidth
        val reqHeight = height.takeIf { it > 0 } ?: dp(120)
        viewScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                decodeSampledWallpaper(wallpaper.imagePath, reqWidth, reqHeight)
            }
            addImageView(cardView, bitmap, isCurrent)
        }
    }

    /** Decode thumbnails near their display size to avoid loading full-resolution images. */
    private fun decodeSampledWallpaper(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        val file = File(path).takeIf { it.exists() } ?: return null
        return decodeSampledBitmapFromFile(file.path, reqWidth, reqHeight)
    }

    private fun addImageView(cardView: CardView, bitmap: Bitmap?, isCurrent: Boolean) {
        val imageView = ImageView(context).apply {
            setImageDrawable(ContextCompat.getDrawable(context, R.drawable.ic_deepshortcut_placeholder))
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = 0f
        }
        cardView.addView(
            imageView,
            FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
        if (bitmap != null) {
            imageView.setImageBitmap(bitmap)
            imageView.animate().alpha(1f).setDuration(200L).withEndAction {
                if (isCurrent) addIconFrameToCenter(cardView)
            }.start()
        }
    }

    private fun setWallpaper(wallpaper: Wallpaper) {
        val currentCardView = track.getChildAt(currentItemIndex) as? CardView ?: return
        val spinner = createLoadingSpinner()
        currentCardView.removeView(iconFrame)
        currentCardView.addView(spinner)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                WallpaperManager.getInstance(context).setBitmap(
                    BitmapFactory.decodeFile(wallpaper.imagePath),
                    null,
                    true,
                    WallpaperManager.FLAG_SYSTEM,
                )
                viewModel.updateWallpaperRank(wallpaper)
            } catch (e: Exception) {
                Log.e("WallpaperCarouselView", "Failed to set wallpaper: ${e.message}")
            } finally {
                withContext(Dispatchers.Main) {
                    currentCardView.removeView(spinner)
                    addIconFrameToCenter(currentCardView)
                }
            }
        }
    }

    private fun createLoadingSpinner() = ProgressBar(context).apply {
        isIndeterminate = true
        layoutParams = FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER
        }
    }

    private fun addIconFrameToCenter(cardView: CardView? = track.getChildAt(currentItemIndex) as? CardView) {
        (iconFrame.parent as? ViewGroup)?.removeView(iconFrame)
        cardView?.addView(
            iconFrame,
            FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER
            },
        )
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        viewScope.cancel()
    }

    private fun animateWidthTransition(newIndex: Int) {
        currentItemIndex = newIndex
        for (i in 0 until track.childCount) {
            val cardView = track.getChildAt(i) as? CardView ?: continue
            val targetWidth = if (i == currentItemIndex) selectedItemWidth else itemWidth
            if (cardView.layoutParams.width != targetWidth) {
                ValueAnimator.ofInt(cardView.layoutParams.width, targetWidth).apply {
                    duration = 220L
                    addUpdateListener {
                        cardView.layoutParams.width = it.animatedValue as Int
                        cardView.requestLayout()
                    }
                    start()
                }
            }
            if (i == currentItemIndex) {
                addIconFrameToCenter(cardView)
                smoothScrollTo(
                    (cardView.left - dp(16)).coerceAtLeast(0),
                    0,
                )
            }
        }
    }
}
