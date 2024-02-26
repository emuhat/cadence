package com.theslarty.cadence.ui.runsession_player

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentTransaction
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager


class RunSessionUIFragment() : Fragment() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        super.onCreateView(inflater, container, savedInstanceState)

        val view = inflater.inflate(R.layout.fragment_session_ui, container, false)

        val ft: FragmentTransaction = requireFragmentManager().beginTransaction()
        val player = DataManager.shared.sessionPlayer
        ft.replace(
            R.id.fragment_container,
            if (player.isCurrentlyPlayingRunSession()) RunSessionPlayerFragment.newInstance(player.runSessionID) else RunSessionChooserFragment()
        )
        ft.commit()

        return view
    }
}

