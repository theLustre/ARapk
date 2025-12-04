package com.example.myapplication

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.ar.core.ArCoreApk
import com.google.ar.core.HitResult
import com.google.ar.core.Plane
import com.google.ar.core.Session
import com.google.ar.sceneform.AnchorNode
import com.google.ar.sceneform.rendering.ModelRenderable
import com.google.ar.sceneform.ux.ArFragment
import com.google.ar.sceneform.ux.TransformableNode

class MainActivity : AppCompatActivity() {

    // AR 相关
    private lateinit var arFragment: ArFragment
    private var modelRenderable: ModelRenderable? = null

    // UI 控件
    private lateinit var tvPerformance: TextView
    private lateinit var btnLocal: Button
    private lateinit var btnCloud: Button
    private lateinit var btnMixed: Button

    // 性能监控
    private var startTime: Long = 0
    private var frameCount: Int = 0
    private var totalDelay: Long = 0

    // 当前划分策略
    private enum class PartitionStrategy {
        LOCAL, CLOUD, MIXED
    }

    private var currentStrategy = PartitionStrategy.LOCAL

    companion object {
        private const val CAMERA_PERMISSION_CODE = 1001
        private const val TAG = "ARPartitionDemo"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // 首先检查 ARCore 是否可用
        checkARCoreAvailability()
    }

    private fun checkARCoreAvailability() {
        val availability = ArCoreApk.getInstance().checkAvailability(this)
        when (availability) {
            ArCoreApk.Availability.SUPPORTED_INSTALLED -> {
                // ARCore 已安装，继续初始化
                initUI()
                checkCameraPermission()
                setupARScene()
                setupButtonListeners()
                startPerformanceMonitoring()
            }
            ArCoreApk.Availability.SUPPORTED_APK_TOO_OLD,
            ArCoreApk.Availability.SUPPORTED_NOT_INSTALLED -> {
                // ARCore 未安装或版本太旧，提示用户安装
                Toast.makeText(
                    this,
                    "需要安装 ARCore 才能使用 AR 功能。\n请通过 OurPlay 或 Google Play 商店搜索 'Google Play Services for AR' 进行安装。",
                    Toast.LENGTH_LONG
                ).show()
                // 尝试安装 ARCore
                try {
                    ArCoreApk.getInstance().requestInstall(this, true) { requestInstallResult ->
                        if (requestInstallResult == ArCoreApk.InstallStatus.INSTALLED) {
                            // 安装成功，重新初始化
                            initUI()
                            checkCameraPermission()
                            setupARScene()
                            setupButtonListeners()
                            startPerformanceMonitoring()
                        } else {
                            Toast.makeText(
                                this,
                                "ARCore 安装失败，请手动通过 OurPlay 安装",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "无法请求安装 ARCore", e)
                    Toast.makeText(
                        this,
                        "无法自动安装 ARCore，请手动通过 OurPlay 搜索 'Google Play Services for AR' 安装",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            ArCoreApk.Availability.UNSUPPORTED_DEVICE_NOT_CAPABLE -> {
                // 设备不支持 ARCore
                Toast.makeText(
                    this,
                    "您的设备不支持 ARCore，无法使用 AR 功能",
                    Toast.LENGTH_LONG
                ).show()
                finish()
            }
            else -> {
                Toast.makeText(
                    this,
                    "ARCore 状态未知: $availability",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun initUI() {
        val fragment = supportFragmentManager.findFragmentById(R.id.arFragment)
        require(fragment is ArFragment) {
            "Fragment with id arFragment must be ArFragment"
        }
        arFragment = fragment

        tvPerformance = findViewById(R.id.tvPerformance)
        btnLocal = findViewById(R.id.btnLocal)
        btnCloud = findViewById(R.id.btnCloud)
        btnMixed = findViewById(R.id.btnMixed)
    }

    private fun checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.CAMERA),
                CAMERA_PERMISSION_CODE
            )
        }
    }

    private fun setupARScene() {
        // 异步加载 3D 模型（一个简单立方体），需要你后续在 res/raw 中放置 cube.obj / cube.mtl
        ModelRenderable.builder()
            .setSource(this, R.raw.cube)
            .build()
            .thenAccept { renderable ->
                modelRenderable = renderable
                Log.d(TAG, "3D 模型加载成功")
            }
            .exceptionally { throwable ->
                Log.e(TAG, "无法加载 3D 模型，确认 raw/cube.* 是否存在", throwable)
                null
            }

        // 点击平面时放置物体并触发“识别”（当前为模拟延迟）
        arFragment.setOnTapArPlaneListener { hitResult: HitResult, plane: Plane, _ ->
            if (modelRenderable == null) {
                Toast.makeText(this, "模型正在加载...", Toast.LENGTH_SHORT).show()
                return@setOnTapArPlaneListener
            }

            startTime = SystemClock.elapsedRealtime()

            val anchor = hitResult.createAnchor()
            val anchorNode = AnchorNode(anchor).apply {
                setParent(arFragment.arSceneView.scene)
            }

            when (currentStrategy) {
                PartitionStrategy.LOCAL -> executeLocalRecognition(anchorNode)
                PartitionStrategy.CLOUD -> executeCloudRecognition(anchorNode)
                PartitionStrategy.MIXED -> executeMixedRecognition(anchorNode)
            }
        }
    }

    private fun setupButtonListeners() {
        btnLocal.setOnClickListener {
            currentStrategy = PartitionStrategy.LOCAL
            updateUIForStrategy()
            Toast.makeText(this, "切换到本地识别模式", Toast.LENGTH_SHORT).show()
        }

        btnCloud.setOnClickListener {
            currentStrategy = PartitionStrategy.CLOUD
            updateUIForStrategy()
            Toast.makeText(this, "切换到云端识别模式", Toast.LENGTH_SHORT).show()
        }

        btnMixed.setOnClickListener {
            currentStrategy = PartitionStrategy.MIXED
            updateUIForStrategy()
            Toast.makeText(this, "切换到混合模式", Toast.LENGTH_SHORT).show()
        }

        // 初始高亮本地模式
        updateUIForStrategy()
    }

    private fun updateUIForStrategy() {
        btnLocal.isSelected = (currentStrategy == PartitionStrategy.LOCAL)
        btnCloud.isSelected = (currentStrategy == PartitionStrategy.CLOUD)
        btnMixed.isSelected = (currentStrategy == PartitionStrategy.MIXED)
    }

    // ============ 模拟的识别方法（后续可替换为真实本地/云端服务） ============

    private fun executeLocalRecognition(anchorNode: AnchorNode) {
        Thread {
            // 模拟本地计算延迟
            Thread.sleep(1000)
            runOnUiThread {
                create3DObject(anchorNode)
                recordPerformance("LOCAL")
            }
        }.start()
    }

    private fun executeCloudRecognition(anchorNode: AnchorNode) {
        Thread {
            // 模拟网络 + 云端处理延迟
            Thread.sleep(500)  // 网络传输
            Thread.sleep(800)  // 云端计算
            Thread.sleep(500)  // 返回
            runOnUiThread {
                create3DObject(anchorNode)
                recordPerformance("CLOUD")
            }
        }.start()
    }

    private fun executeMixedRecognition(anchorNode: AnchorNode) {
        Thread {
            // 模拟本地预处理 + 云端识别
            Thread.sleep(300)
            Thread.sleep(600)
            runOnUiThread {
                create3DObject(anchorNode)
                recordPerformance("MIXED")
            }
        }.start()
    }

    private fun create3DObject(anchorNode: AnchorNode) {
        val node = TransformableNode(arFragment.transformationSystem).apply {
            setParent(anchorNode)
            renderable = modelRenderable
            select()
        }
        Log.d(TAG, "创建 3D 对象: $node")
    }

    private fun recordPerformance(mode: String) {
        val endTime = SystemClock.elapsedRealtime()
        val delay = endTime - startTime

        frameCount++
        totalDelay += delay
        val avgDelay = if (frameCount > 0) totalDelay / frameCount else 0

        val text = "策略: $mode | 延迟: ${delay}ms | 平均: ${avgDelay}ms"
        tvPerformance.text = text
        Log.d(TAG, "第 $frameCount 次 - $text")
    }

    private fun startPerformanceMonitoring() {
        Thread {
            while (!isFinishing) {
                Thread.sleep(1000)
                // 预留：可在此更新更多性能指标（CPU/GPU/网络等）
            }
        }.start()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_PERMISSION_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "相机权限已授予", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "需要相机权限才能使用AR功能", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }
}
