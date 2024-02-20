package com.theslarty.cadence.ui.song_editor

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.theslarty.cadence.R
import kotlin.time.*


class TapBPMActivity : AppCompatActivity() {

    private lateinit var textView: TextView

    @OptIn(ExperimentalTime::class)
    private val _timeSource = TimeSource.Monotonic

    @OptIn(ExperimentalTime::class)
    private var _startTime: TimeMark? = null

    private var meanX = 0.0
    private var meanY = 0.0
    private var varX = 0.0
    private var covXY = 0.0
    private var n = 0.0
    private var bpm = 0.0

    @OptIn(ExperimentalTime::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tap_bpm_activity)

        textView = findViewById<TextView>(R.id.found_songs_text)
        textView.text = "Suckit"

        var finishButton = findViewById<Button>(R.id.finish_button)
        finishButton.setOnClickListener(View.OnClickListener {
            val returnIntent = Intent()
            returnIntent.putExtra("bpm", bpm.toFloat())
            setResult(RESULT_OK, returnIntent)
            finish()
        })

        var resetButton = findViewById<Button>(R.id.reset_button)
        resetButton.setOnClickListener(View.OnClickListener {
            meanX = 0.0
            meanY = 0.0
            varX = 0.0
            covXY = 0.0
            n = 0.0
            _startTime = null
            textView.text = "---"
            finishButton.setEnabled(false)
        })

        var tapButton = findViewById<Button>(R.id.tap_button)
        tapButton.setOnClickListener(View.OnClickListener {

            if (_startTime == null) {
                _startTime = _timeSource.markNow()
                return@OnClickListener
            }

            val mark = _startTime!!.elapsedNow()
            n += 1

            var x = n
            var y = mark.toDouble(DurationUnit.SECONDS)
            var dx = x - meanX
            var dy = y - meanY
            varX += (((n - 1) / n) * dx * dx - varX) / n
            covXY += (((n - 1) / n) * dx * dy - covXY) / n
            meanX += dx / n
            meanY += dy / n

            var a = covXY / varX
            var b = meanY - a * meanX

            if (n > 1) {
                bpm = 60.0 / a
                textView.text = bpm.toString()// + " " + b.toString()
                finishButton.setEnabled(true)
            }

            //https://stats.stackexchange.com/questions/23481/are-there-algorithms-for-computing-running-linear-or-logistic-regression-param
        })
    }
}
