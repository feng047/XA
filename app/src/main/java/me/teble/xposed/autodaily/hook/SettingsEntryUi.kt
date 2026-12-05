package me.teble.xposed.autodaily.hook

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.FrameLayout
import me.teble.xposed.autodaily.activity.module.ModuleActivity
import me.teble.xposed.autodaily.hook.base.hostApp
import me.teble.xposed.autodaily.utils.LogUtil
import me.teble.xposed.autodaily.zygisk.ZygiskEntry
import java.util.Collections
import java.util.IdentityHashMap

/** Independent UI entry: no settings-provider hook, no host list or TCQT view changes. */
internal object SettingsEntryUi : Application.ActivityLifecycleCallbacks {
    const val MAIN_FRAGMENT = "com.tencent.mobileqq.setting.main.MainSettingFragment"
    private const val ENTRY_TAG = "me.teble.xposed.autodaily.settings.entry.z08"
    private val applications = Collections.newSetFromMap(IdentityHashMap<Application, Boolean>())
    private val resumed = Collections.newSetFromMap(IdentityHashMap<Activity, Boolean>())

    @Synchronized fun install() {
        // Some QQ releases delegate Application.onCreate to a separate Application.
        listOfNotNull(ZygiskEntry.lifecycleApplication, hostApp).forEach { app ->
            if (applications.add(app)) {
                try {
                    app.registerActivityLifecycleCallbacks(this)
                    diagnostic("registered")
                } catch (_: Throwable) {
                    applications.remove(app)
                    diagnostic("registration failed")
                }
            }
        }
    }

    private fun diagnostic(state: String) {
        runCatching { LogUtil.i("XA settings entry: $state") }
    }

    // Only the explicitly identified settings fragment, or a visible/resumed fragment
    // reported by the host's fragment manager. Never infer from UI text or other apps.
    private fun isSettings(activity: Activity): Boolean {
        if (activity is ModuleActivity) return false
        if (activity.intent?.getStringExtra("public_fragment_class") == MAIN_FRAGMENT) return true
        val manager = runCatching {
            activity.javaClass.getMethod("getSupportFragmentManager").invoke(activity)
        }.getOrNull() ?: return false
        val fragments = runCatching {
            manager.javaClass.getMethod("getFragments").invoke(manager) as? List<*>
        }.getOrNull() ?: return false
        return fragments.any { fragment ->
            fragment != null && fragment.javaClass.name == MAIN_FRAGMENT && runCatching {
                val view = fragment.javaClass.getMethod("getView").invoke(fragment) as? View
                val active = fragment.javaClass.getMethod("isResumed").invoke(fragment) == true
                active && view?.isShown == true
            }.getOrDefault(false)
        }
    }

    private fun dp(activity: Activity, value: Int): Int =
        (value * activity.resources.displayMetrics.density + 0.5f).toInt()

    private fun update(activity: Activity, lastAttempt: Boolean) {
        if (!resumed.contains(activity) || activity.isFinishing || activity.isDestroyed) return
        try {
            if (!isSettings(activity)) {
                remove(activity)
                return
            }
            val root = activity.findViewById<ViewGroup>(android.R.id.content) as? FrameLayout
            if (root == null || !root.isAttachedToWindow) {
                if (lastAttempt) diagnostic("view unavailable")
                return
            }
            if (root.findViewWithTag<View>(ENTRY_TAG) != null) return
            val button = Button(activity).apply {
                tag = ENTRY_TAG
                text = "XAutoDaily 设置"
                isAllCaps = false
                contentDescription = "打开 XAutoDaily 设置"
                setOnClickListener {
                    diagnostic("open requested")
                    try {
                        activity.startActivity(Intent(activity, ModuleActivity::class.java))
                    } catch (_: Throwable) {
                        diagnostic("open failed")
                    }
                }
            }
            val bottomInset = if (Build.VERSION.SDK_INT >= 30) {
                root.rootWindowInsets?.getInsets(WindowInsets.Type.systemBars())?.bottom ?: 0
            } else {
                @Suppress("DEPRECATION")
                root.rootWindowInsets?.systemWindowInsetBottom ?: 0
            }
            val params = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply {
                marginEnd = dp(activity, 16)
                bottomMargin = dp(activity, 16) + bottomInset
            }
            root.addView(button, params)
            diagnostic("shown")
        } catch (_: Throwable) {
            diagnostic("attach failed")
        }
    }

    private fun remove(activity: Activity) {
        runCatching {
            val root = activity.findViewById<ViewGroup>(android.R.id.content) ?: return@runCatching
            val button = root.findViewWithTag<View>(ENTRY_TAG) ?: return@runCatching
            (button.parent as? ViewGroup)?.removeView(button)
            diagnostic("removed")
        }
    }

    override fun onActivityResumed(activity: Activity) {
        if (!resumed.add(activity)) return
        // Bounded retries cover delayed fragment/content creation. No polling thread.
        runCatching {
            val decor = activity.window.decorView
            for (delay in longArrayOf(0, 200, 700, 1500)) {
                decor.postDelayed({ update(activity, delay == 1500L) }, delay)
            }
        }.onFailure { diagnostic("attach failed") }
    }
    override fun onActivityPaused(activity: Activity) { resumed.remove(activity); remove(activity) }
    override fun onActivityDestroyed(activity: Activity) { resumed.remove(activity); remove(activity) }
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
