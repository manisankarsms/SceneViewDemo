package com.example.sceneviewdemo

import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import io.github.sceneview.SceneView
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.loaders.ModelLoader
import io.github.sceneview.math.Color
import io.github.sceneview.math.Position
import io.github.sceneview.node.GeometryNode
import io.github.sceneview.node.ModelNode
import io.github.sceneview.node.SphereNode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.sqrt

class MainActivity : AppCompatActivity() {
    private lateinit var sceneView: SceneView
    private lateinit var modelLoader: ModelLoader
    private lateinit var materialLoader: MaterialLoader
    private lateinit var btnMeasure: Button

    private var measureMode: String? = null
    private val selectedPoints = mutableListOf<Position>()
    private var isMeasuring = false

    private var lengthMeasurement: Float? = null
    private var widthMeasurement: Float? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        sceneView = findViewById(R.id.sceneView)
        modelLoader = ModelLoader(engine = sceneView.engine, context = this)
        materialLoader = MaterialLoader(engine = sceneView.engine, context = this)
        btnMeasure = findViewById(R.id.btnMeasure)

        // Get the mode from intent
        measureMode = intent.getStringExtra("mode")
        val modelUri = intent.data?.toString() ?: "file:///android_asset/models/sample.glb"
        loadModelFromUri(modelUri)

        // Set up measure button
        val modeType = when (measureMode) {
            "measure_length" -> "Length"
            "measure_width" -> "Width"
            else -> null
        }

        if (modeType != null) {
            btnMeasure.text = "Start Measuring $modeType"
            btnMeasure.setOnClickListener { toggleMeasureMode(modeType) }
        } else {
            btnMeasure.visibility = Button.GONE
        }

        findViewById<Button>(R.id.btnReset).setOnClickListener { resetMeasurements() }
    }

    private fun toggleMeasureMode(type: String) {
        isMeasuring = !isMeasuring
        if (isMeasuring) {
            btnMeasure.text = "Cancel Measuring"
            btnMeasure.setBackgroundColor(resources.getColor(android.R.color.holo_red_light, null))
            enableMeasureMode(type)
            selectedPoints.clear()
            Toast.makeText(this, "Measurement mode ON - Tap two points", Toast.LENGTH_SHORT).show()
        } else {
            btnMeasure.text = "Start Measuring $type"
            btnMeasure.setBackgroundColor(resources.getColor(android.R.color.holo_blue_light, null))
            disableMeasureMode()
            selectedPoints.clear()
            Toast.makeText(this, "Measurement mode OFF", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadModelFromUri(modelUri: String) {
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val modelInstance = modelLoader.loadModelInstance(modelUri)
                val modelNode = modelInstance?.let {
                    ModelNode(
                        modelInstance = it,
                        autoAnimate = true,
                        scaleToUnits = 1.0f,
                        centerOrigin = Position(0.0f, 0.0f, 0.0f)
                    )
                }

                // Clear old models (but keep measurement nodes)
                sceneView.childNodes.toList().forEach {
                    if (it !is SphereNode && it !is GeometryNode) {
                        sceneView.removeChildNode(it)
                    }
                }

                // Add new model
                modelNode?.let { sceneView.addChildNode(it) }

                // Move camera slightly back
                sceneView.cameraNode.position = Position(0.0f, 0.0f, 3.0f)
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(this@MainActivity, "Failed to load model", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun enableMeasureMode(type: String) {
        sceneView.onTouchEvent = { motionEvent, hitResult ->
            if (isMeasuring && motionEvent.action == android.view.MotionEvent.ACTION_UP) {
                val position = hitResult?.worldPosition
                if (position != null && selectedPoints.size < 2) {
                    selectedPoints.add(position)
                    addPointMarker(position, type)
                    Toast.makeText(this, "Point ${selectedPoints.size} selected", Toast.LENGTH_SHORT).show()

                    if (selectedPoints.size == 2) {
                        val distance = calculateDistance(selectedPoints[0], selectedPoints[1])
                        drawLine(selectedPoints[0], selectedPoints[1], type)

                        // Store measurement
                        when (type) {
                            "Length" -> lengthMeasurement = distance
                            "Width" -> widthMeasurement = distance
                        }

                        // Display result
                        val result = buildString {
                            append("$type: ${"%.2f".format(distance)} units\n")
                            if (lengthMeasurement != null && widthMeasurement != null) {
                                append("\nLength: ${"%.2f".format(lengthMeasurement)} units\n")
                                append("Width: ${"%.2f".format(widthMeasurement)} units\n")
                                val area = lengthMeasurement!! * widthMeasurement!!
                                append("Area: ${"%.2f".format(area)} sq units")
                            }
                        }
                        Toast.makeText(this, result, Toast.LENGTH_LONG).show()

                        // Clear points, but KEEP isMeasuring = true to allow immediate second measurement
                        selectedPoints.clear()
                    }
                }
                true // Consume the event when measuring
            } else {
                false // Let camera controls work when not measuring
            }
        }
    }

    private fun disableMeasureMode() {
        sceneView.onTouchEvent = { _, _ -> false }
    }

    private fun addPointMarker(position: Position, type: String) {
        CoroutineScope(Dispatchers.Main).launch {
            try {
                // Choose color based on measurement type
                val color = when (type) {
                    "Length" -> Color(1.0f, 0.0f, 0.0f) // Red
                    "Width" -> Color(0.0f, 0.0f, 1.0f) // Blue
                    else -> Color(0.0f, 1.0f, 0.0f) // Green
                }

                // 1. Create the material instance
                val materialInstance = materialLoader.createColorInstance(color)

                // 2. Create a small sphere as a marker
                val marker = SphereNode(
                    engine = sceneView.engine,
                    radius = 0.02f,
                ).apply {
                    this.position = position
                }

                // 3. FIX: Explicitly set the material instance on the model instance
//                materialInstance?.let {
//                    marker.modelInstance.setMaterialInstance(it)
//                }

                sceneView.addChildNode(marker)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun drawLine(start: Position, end: Position, type: String) {
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val color = when (type) {
                    "Length" -> Color(1.0f, 0.0f, 0.0f) // Red
                    "Width" -> Color(0.0f, 0.0f, 1.0f) // Blue
                    else -> Color(0.0f, 1.0f, 0.0f) // Green
                }

                val direction = Position(
                    end.x - start.x,
                    end.y - start.y,
                    end.z - start.z
                )

                // Optimized segments for performance
                val numSegments = 10

                // 1. Create the material instance outside the loop
                val materialInstance = materialLoader.createColorInstance(color)

                for (i in 1 until numSegments) {
                    val t = i.toFloat() / numSegments
                    val pointOnLine = Position(
                        start.x + direction.x * t,
                        start.y + direction.y * t,
                        start.z + direction.z * t
                    )

                    val lineSphere = SphereNode(
                        engine = sceneView.engine,
                        radius = 0.005f,
                    ).apply {
                        this.position = pointOnLine
                    }

                    // 2. FIX: Explicitly set the material instance on the model instance
//                    materialInstance?.let {
//                        lineSphere.modelInstance.setMaterialInstance(it)
//                    }

                    sceneView.addChildNode(lineSphere)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(this@MainActivity, "Failed to draw line", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun calculateDistance(p1: Position, p2: Position): Float {
        return sqrt(
            (p2.x - p1.x).pow(2) +
                    (p2.y - p1.y).pow(2) +
                    (p2.z - p1.z).pow(2)
        )
    }

    private fun resetMeasurements() {
        // Remove all sphere and geometry nodes
        sceneView.childNodes.toList().forEach {
            if (it is SphereNode || it is GeometryNode) {
                sceneView.removeChildNode(it)
            }
        }
        selectedPoints.clear()
        lengthMeasurement = null
        widthMeasurement = null

        // Reset measure mode if active
        if (isMeasuring) {
            isMeasuring = false
            val modeType = when (measureMode) {
                "measure_length" -> "Length"
                "measure_width" -> "Width"
                else -> ""
            }
            btnMeasure.text = "Start Measuring $modeType"
            btnMeasure.setBackgroundColor(resources.getColor(android.R.color.holo_blue_light, null))
            disableMeasureMode()
        }
        Toast.makeText(this, "Measurements reset", Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        super.onDestroy()
        sceneView.destroy()
    }
}