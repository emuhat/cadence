package com.theslarty.cadence.ui.session_editor

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Spinner
import androidx.appcompat.app.AppCompatActivity
import com.theslarty.cadence.R


class SessionEditActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_session_edit)

        supportActionBar!!.title = "Create Session"

        val spinner = findViewById<Spinner>(R.id.playlist_spinner)
        spinner.adapter = ArrayAdapter<String>(
            this, R.layout.simple_list_item, R.id.textView, arrayOf("one", "two", "three")
        )
    }

    override fun onDestroy() {
        super.onDestroy()
    }
}
