package com.theslarty.cadence.ui.song_editor

import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.theslarty.cadence.R
import com.theslarty.cadence.core.SongScanner

class SongScanActivity : AppCompatActivity() {

    private lateinit var _textView: TextView
    private lateinit var _stopScanButton: Button
    private lateinit var _spinner: ProgressBar
    private var _scanner = SongScanner()
    private var _nSongsFound = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_song_scanner)

        _textView = findViewById<TextView>(R.id.found_songs_text)
        _stopScanButton = findViewById<Button>(R.id.stop_scan_button)
        _spinner = findViewById<ProgressBar>(R.id.data_extractor_spinner)

        val onNewSongFound: (Int) -> Unit = { nSongsFound: Int ->
            _nSongsFound = nSongsFound
            Log.d("LIZARD", "Found $_nSongsFound new songs..." + nSongsFound)
            _textView.text = "found songs: " + nSongsFound
        }

        _scanner.setOnNewSongFound(onNewSongFound)

        val onFinished: () -> Unit = { ->
            Log.d("LIZARD", "scan finished")
            _textView.text = "Done: found $_nSongsFound new songs"
            _stopScanButton.visibility = android.view.View.GONE
            _spinner.visibility = android.view.View.GONE
        }

        _scanner.setOnFinished(onFinished)

        _stopScanButton.setOnClickListener(View.OnClickListener {
            _scanner.stopScan()
            _textView.text = "Stopping..."
        })

        if (ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.READ_MEDIA_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
        } else {
            ActivityCompat.requestPermissions(
                this, arrayOf(android.Manifest.permission.READ_MEDIA_AUDIO), 1
            )
        }

        _scanner.startScan()
    }
}
