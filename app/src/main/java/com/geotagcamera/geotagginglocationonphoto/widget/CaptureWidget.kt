package com.geotagcamera.geotagginglocationonphoto.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.geotagcamera.geotagginglocationonphoto.MainActivity
import com.geotagcamera.geotagginglocationonphoto.R
import com.geotagcamera.geotagginglocationonphoto.i18n.tr

/** The page a shortcut or the widget opens. */
enum class QuickPage { CAMERA, GALLERY }

fun quickIntent(context: Context, page: QuickPage): Intent = Intent(context, MainActivity::class.java)
    .setAction(Intent.ACTION_VIEW)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    .putExtra(MainActivity.EXTRA_PAGE, page.name)

/** Long press on the app icon. Set by the app, not in XML, so the words follow the app's language. */
fun setQuickShortcuts(context: Context) {
    fun item(page: QuickPage, label: String, icon: Int) = ShortcutInfoCompat.Builder(context, page.name)
        .setShortLabel(label).setIcon(IconCompat.createWithResource(context, icon)).setIntent(quickIntent(context, page)).build()
    ShortcutManagerCompat.setDynamicShortcuts(
        context,
        listOf(item(QuickPage.CAMERA, tr("Take a photo"), R.drawable.ic_shortcut_camera), item(QuickPage.GALLERY, tr("Gallery"), R.drawable.ic_shortcut_gallery))
    )
}

/** The home-screen widget: the camera, and the gallery beside it. It shows no photo and no place, so a locked or shared screen tells nothing. */
class CaptureWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        fun open(page: QuickPage) = PendingIntent.getActivity(
            context, page.ordinal, quickIntent(context, page), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val views = RemoteViews(context.packageName, R.layout.widget_capture).apply {
            setTextViewText(R.id.widget_camera_label, tr("Take a photo"))
            setContentDescription(R.id.widget_gallery, tr("Gallery"))
            setOnClickPendingIntent(R.id.widget_camera, open(QuickPage.CAMERA))
            setOnClickPendingIntent(R.id.widget_gallery, open(QuickPage.GALLERY))
        }
        manager.updateAppWidget(ids, views)
    }
}
