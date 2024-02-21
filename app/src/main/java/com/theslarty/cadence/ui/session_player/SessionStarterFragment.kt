package com.theslarty.cadence.ui.session_player

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.CompoundButton
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentTransaction
import com.theslarty.cadence.R
import com.theslarty.cadence.ui.session_editor.SessionEditActivity

class SessionStarterFragment() : Fragment() {

    companion object {
        val DEFAULT_LOG_STATE = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        super.onCreateView(inflater, container, savedInstanceState)
        val view = inflater.inflate(R.layout.fragment_session_starter, container, false)

        // On session start... replace this fragment with a player fragment
        view.findViewById<Button>(R.id.start_session_button)
            .setOnClickListener(View.OnClickListener {
                maybeStartSession()
            })

        view.findViewById<Button>(R.id.add_session_button).setOnClickListener(View.OnClickListener {
            val myIntent = Intent(activity, SessionEditActivity::class.java)
//                myIntent.putExtra("songid", _testCases.from!!.value)
//                context.startActivityForResult(myIntent, 0)
            context?.startActivity(myIntent)
        })

        return view
    }

    private fun maybeStartSession() {
        val checkBoxView = View.inflate(context, R.layout.alert_start_session_layout, null)
        val checkBox = checkBoxView.findViewById<View>(R.id.checkbox) as CheckBox
        checkBox.setOnCheckedChangeListener(object : CompoundButton.OnCheckedChangeListener {
            override fun onCheckedChanged(buttonView: CompoundButton?, isChecked: Boolean) {
                // Save to shared preferences
//                Toast.makeText(context, "Checked? ${isChecked}", Toast.LENGTH_SHORT).show()
            }
        })
        checkBox.isChecked = DEFAULT_LOG_STATE
        checkBox.text = "Log play history"

        val builder = AlertDialog.Builder(context)
        builder.setTitle("Start Session")
        builder.setMessage("Start My Cool Session?").setView(checkBoxView).setCancelable(true)
            .setPositiveButton("Start") { dialog, id ->
                startSession()
            }.setNegativeButton(
                "Cancel"
            ) { dialog, id -> dialog.cancel() }.show()
    }

    private fun startSession() {
        val ft: FragmentTransaction = requireFragmentManager().beginTransaction()
        ft.replace(this.id, SessionPlayerFragment())
        ft.commit()
    }
}

