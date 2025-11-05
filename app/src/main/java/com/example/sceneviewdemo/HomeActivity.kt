package com.example.sceneviewdemo

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import android.widget.Button
import android.widget.Toast

class HomeActivity : AppCompatActivity() {

    private var selectedGlbUri: Uri? = null

    // File picker to load a GLB from device storage
    private val filePicker =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                selectedGlbUri = uri
                openViewer(uri)
            } else {
                Toast.makeText(this, "No file selected", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        findViewById<Button>(R.id.btnCapture1).setOnClickListener {
            openViewerWithMode("capture1")
        }

        findViewById<Button>(R.id.btnCapture2).setOnClickListener {
            openViewerWithMode("capture2")
        }

        findViewById<Button>(R.id.btnMeasureLength).setOnClickListener {
            openViewerWithMode("measure_length")
        }

        findViewById<Button>(R.id.btnMeasureWidth).setOnClickListener {
            openViewerWithMode("measure_width")
        }

        findViewById<Button>(R.id.btnLoadFile).setOnClickListener {
            filePicker.launch("model/*")
        }
    }

    private fun openViewerWithMode(mode: String) {
        val intent = Intent(this, MainActivity::class.java)
        intent.putExtra("mode", mode)
        startActivity(intent)
    }

    private fun openViewer(uri: Uri) {
        val intent = Intent(this, MainActivity::class.java)
        intent.data = uri
        startActivity(intent)
    }
}
