package com.parentalcontrol.ui

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.widget.ViewPager2
import com.parentalcontrol.R
import com.parentalcontrol.data.AppPreferences
import com.parentalcontrol.data.repository.UploadRepository
import com.parentalcontrol.service.MonitorForegroundService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class SetupActivity : AppCompatActivity() {

    @Inject lateinit var appPreferences: AppPreferences
    @Inject lateinit var uploadRepository: UploadRepository

    companion object {
        const val EXTRA_JUMP_TO_STEP = "jump_to_step"
        const val STEP_ACCESSIBILITY = 0
        const val STEP_USAGE_STATS = 1
        const val STEP_LOCATION = 2
        const val STEP_SCREENSHOT = 3
    }

    private lateinit var viewPager: ViewPager2
    private lateinit var btnNext: Button
    private lateinit var tvStepCounter: TextView
    private lateinit var llDots: LinearLayout
    private lateinit var adapter: SetupStepAdapter

    private var mediaProjectionResultCode: Int = -1
    private var mediaProjectionData: Intent? = null

    // ── Activity Result Launchers ─────────────────────────────────────────────

    private val locationPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val fine = grants[android.Manifest.permission.ACCESS_FINE_LOCATION] == true
        val background = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q ||
                grants[android.Manifest.permission.ACCESS_BACKGROUND_LOCATION] == true
        adapter.setGranted(STEP_LOCATION, fine && background)
        refreshNextButton()
    }

    private val screenshotPermLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            mediaProjectionResultCode = result.resultCode
            mediaProjectionData = result.data
            adapter.setGranted(STEP_SCREENSHOT, true)
            refreshNextButton()
        }
    }

    private val settingsReturnLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        // Re-check after returning from system settings
        recheckCurrentStep()
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setup)

        viewPager = findViewById(R.id.view_pager)
        btnNext = findViewById(R.id.btn_next)
        tvStepCounter = findViewById(R.id.tv_step_counter)
        llDots = findViewById(R.id.ll_dots)

        val steps = buildStepData()
        adapter = SetupStepAdapter(steps, onGrantClick = ::onGrantClicked)
        viewPager.adapter = adapter
        viewPager.isUserInputEnabled = false  // programmatic navigation only
        buildDots(steps.size)

        btnNext.setOnClickListener { advanceOrFinish() }

        // Jump to a specific step if requested (e.g., from BootReceiver notification)
        intent.getIntExtra(EXTRA_JUMP_TO_STEP, -1).takeIf { it >= 0 }?.let { step ->
            viewPager.setCurrentItem(step, false)
        }

        refreshAllSteps()
        updatePageUi(0)
    }

    override fun onResume() {
        super.onResume()
        recheckCurrentStep()
    }

    // ── Step Data ─────────────────────────────────────────────────────────────

    private fun buildStepData(): List<SetupStep> = listOf(
        SetupStep(
            iconRes = android.R.drawable.ic_menu_compass,
            title = "无障碍权限",
            description = "需要无障碍权限来监控应用使用情况，记录孩子的应用切换和输入行为。",
            grantLabel = "前往设置开启"
        ),
        SetupStep(
            iconRes = android.R.drawable.ic_menu_agenda,
            title = "使用统计权限",
            description = "需要使用统计权限来记录每个应用的使用时长，帮助家长了解孩子的手机使用习惯。",
            grantLabel = "前往设置开启"
        ),
        SetupStep(
            iconRes = android.R.drawable.ic_menu_mylocation,
            title = "位置权限",
            description = "需要位置权限来追踪孩子的实时位置，确保孩子的人身安全。\n\nAndroid 10+ 还需授予「始终允许」以支持后台定位。",
            grantLabel = "授予位置权限"
        ),
        SetupStep(
            iconRes = android.R.drawable.ic_menu_camera,
            title = "截图权限",
            description = "需要截图权限来定期记录屏幕内容，帮助家长了解孩子的应用使用情况。",
            grantLabel = "授予截图权限"
        )
    )

    // ── Grant Handlers ────────────────────────────────────────────────────────

    private fun onGrantClicked(step: Int) {
        when (step) {
            STEP_ACCESSIBILITY -> openAccessibilitySettings()
            STEP_USAGE_STATS -> openUsageStatsSettings()
            STEP_LOCATION -> requestLocationPermission()
            STEP_SCREENSHOT -> requestScreenshotPermission()
        }
    }

    private fun openAccessibilitySettings() {
        settingsReturnLauncher.launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun openUsageStatsSettings() {
        settingsReturnLauncher.launch(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }

    private fun requestLocationPermission() {
        val perms = mutableListOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            perms.add(android.Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
        locationPermLauncher.launch(perms.toTypedArray())
    }

    private fun requestScreenshotPermission() {
        // Android 14+: the foreground service must hold MEDIA_PROJECTION type BEFORE
        // the user sees the consent dialog. Start (or signal) the service now so
        // that getMediaProjection() will be accepted later.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val prepareIntent = Intent(this, MonitorForegroundService::class.java).apply {
                action = MonitorForegroundService.ACTION_PREPARE_MEDIA_PROJECTION
            }
            ContextCompat.startForegroundService(this, prepareIntent)
        }
        val mgr = getSystemService(MediaProjectionManager::class.java)
        screenshotPermLauncher.launch(mgr.createScreenCaptureIntent())
    }

    // ── State Checks ──────────────────────────────────────────────────────────

    private fun recheckCurrentStep() {
        refreshAllSteps()
        refreshNextButton()
    }

    private fun refreshAllSteps() {
        adapter.setGranted(STEP_ACCESSIBILITY, isAccessibilityGranted())
        adapter.setGranted(STEP_USAGE_STATS, isUsageStatsGranted())
        adapter.setGranted(STEP_LOCATION, isLocationGranted())
        // Screenshot state is only set via launcher result; preserve existing
    }

    private fun isAccessibilityGranted(): Boolean {
        val cn = ComponentName(packageName, com.parentalcontrol.service.MonitorAccessibilityService::class.java.canonicalName!!)
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        return enabled.split(':').any { it.equals(cn.flattenToString(), ignoreCase = true) }
    }

    private fun isUsageStatsGranted(): Boolean {
        val ops = getSystemService(AppOpsManager::class.java)
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun isLocationGranted(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!fineGranted) return false

        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    // ── Navigation ────────────────────────────────────────────────────────────

    private fun advanceOrFinish() {
        val current = viewPager.currentItem
        if (current < adapter.itemCount - 1) {
            val next = current + 1
            viewPager.setCurrentItem(next, true)
            updatePageUi(next)
        } else {
            onSetupComplete()
        }
    }

    private fun refreshNextButton() {
        val current = viewPager.currentItem
        btnNext.isEnabled = adapter.isGranted(current)
        btnNext.text = if (current == adapter.itemCount - 1) "完成设置" else "下一步"
    }

    private fun updatePageUi(page: Int) {
        tvStepCounter.text = "${page + 1} / ${adapter.itemCount}"
        updateDots(page)
        refreshNextButton()
    }

    // ── Dots Indicator ────────────────────────────────────────────────────────

    private fun buildDots(count: Int) {
        llDots.removeAllViews()
        repeat(count) {
            val dot = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(12, 12).apply {
                    marginStart = 6; marginEnd = 6
                }
                setImageResource(android.R.drawable.presence_away)
            }
            llDots.addView(dot)
        }
    }

    private fun updateDots(active: Int) {
        for (i in 0 until llDots.childCount) {
            val dot = llDots.getChildAt(i) as? ImageView ?: continue
            dot.setImageResource(
                if (i == active) android.R.drawable.presence_online
                else android.R.drawable.presence_away
            )
        }
    }

    // ── Final Binding ─────────────────────────────────────────────────────────

    private fun onSetupComplete() {
        btnNext.isEnabled = false
        btnNext.text = "正在绑定…"

        lifecycleScope.launch {
            // Reuse persisted token so re-running setup on the same phone updates the
            // existing device row instead of creating a duplicate.
            var secret = appPreferences.deviceSecret.first()
            if (secret.isEmpty()) {
                secret = UUID.randomUUID().toString()
                appPreferences.setDeviceSecret(secret)
            }

            val result = uploadRepository.bindDevice(userId = 1)
            result.onFailure {
                val detail = it.message?.takeIf { m -> m.isNotBlank() } ?: it.toString()
                Toast.makeText(this@SetupActivity, "绑定失败：$detail", Toast.LENGTH_LONG).show()
                btnNext.isEnabled = true
                btnNext.text = "完成设置"
                return@launch
            }

            // Pass MediaProjection token to the foreground service
            val serviceIntent = Intent(this@SetupActivity, MonitorForegroundService::class.java).apply {
                action = MonitorForegroundService.ACTION_START
                mediaProjectionData?.let { data ->
                    putExtra(MonitorForegroundService.EXTRA_RESULT_CODE, mediaProjectionResultCode)
                    putExtra(MonitorForegroundService.EXTRA_PROJECTION_DATA, data)
                }
            }
            ContextCompat.startForegroundService(this@SetupActivity, serviceIntent)

            // Show success state. Calling finish() immediately after binding looks like a
            // crash to the user because the app silently returns to the launcher.
            // Instead, show a clear completion state and let the user dismiss manually.
            showSetupSuccess()
        }
    }

    private fun showSetupSuccess() {
        tvStepCounter.text = "设置完成"
        viewPager.visibility = View.INVISIBLE
        llDots.visibility = View.INVISIBLE

        btnNext.text = "关闭"
        btnNext.isEnabled = true
        btnNext.setOnClickListener { finish() }
    }
}
