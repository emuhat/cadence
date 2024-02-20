package com.theslarty.cadence.ui.session_player

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentTransaction
import com.theslarty.cadence.R
import com.theslarty.cadence.ui.session_editor.SessionEditActivity


class SessionStarterFragment() : Fragment() {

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
                val ft: FragmentTransaction = requireFragmentManager().beginTransaction()
                ft.replace(this.id, SessionPlayerFragment())
                ft.commit()
            })

        view.findViewById<Button>(R.id.add_session_button)
            .setOnClickListener(View.OnClickListener {
                val myIntent = Intent(activity, SessionEditActivity::class.java)
//                myIntent.putExtra("songid", _testCases.from!!.value)
//                context.startActivityForResult(myIntent, 0)
                context?.startActivity(myIntent)
            })

        return view
    }

}

