package com.theslarty.cadence.ui.runsession_player

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.View.OnLongClickListener
import android.view.ViewGroup
import android.widget.Button
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentTransaction
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.databinding.FragmentSessionPlayerBinding
import com.theslarty.cadence.media.SessionPlayer
import com.theslarty.cadence.media.session.SessionHelpers
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.id.RunSessionID
import com.theslarty.cadence.types.id.SongID
import com.theslarty.cadence.types.playlog.PlayEventType
import kotlin.math.roundToInt


class RunSessionPlayerFragment : Fragment() {

    companion object {
        val VOLUME_INCREMENT = 5

        private const val ARG_SESSION_ID = "sessionID"

        @JvmStatic
        fun newInstance(runSessionID: RunSessionID) = RunSessionPlayerFragment().apply {
            arguments = Bundle().apply {
                putInt(ARG_SESSION_ID, runSessionID.value)
            }
        }
    }

    private var _runSessionID: RunSessionID? = null
    private var _binding: FragmentSessionPlayerBinding? = null
    private val binding get() = _binding!!
    private var _mediaNotifications: SessionPlayer.Notifications? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            _runSessionID = RunSessionID(it.getInt(ARG_SESSION_ID))
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {

        _binding = FragmentSessionPlayerBinding.inflate(inflater, container, false)
        val root: View = binding.root
        val playPauseButton: Button = binding.playPauseButton
        val nextButton: Button = binding.nextButton

//        var notifications = SessionPlayer.Notifications()
//        notifications.onSongStarted = { id: SongID ->
////            Log.d("LIZARD", "SONG STARTED PLAYING FROM FRAGMENT " + song.filename)
////            textView.text = song.title + " " + song.artist + " " + song.album
//        }
//
//        notifications.onPosChanged = { pos: Float ->
////            Log.d("LIZARD", "SONG STARTED PLAYING FROM FRAGMENT " + song.filename)
////            textView.text = song.title + " " + song.artist + " " + song.album
//        }
//
        val sessionPlayer = DataManager.shared.sessionPlayer

        _mediaNotifications = makeNotifications()
        sessionPlayer.addObserver(_mediaNotifications!!)

        val player = DataManager.shared.sessionPlayer

        playPauseButton.setOnClickListener(View.OnClickListener {
//            val player = DataManager.shared.sessionPlayer
//
//            if (player.curState == SessionPlayer.State.PLAYING) {
//                player.stopPlaying()
//                return@OnClickListener
//            } else {
//                startMeUp()
//            }
        })

        binding.cadenceMinusOneButton.setOnClickListener(View.OnClickListener {
            if (player.isCurrentlyPlayingSession() && player.curCadence != null) {
                val newCadence = player.curCadence!!.minus(1.0f)
                player.trySetCadence(newCadence)
                binding.cadenceText.text = newCadence.roundToInt().toString()
            }
        })

        binding.cadencePlusOneButton.setOnClickListener(View.OnClickListener {
            if (player.isCurrentlyPlayingSession() && player.curCadence != null) {
                val newCadence = player.curCadence!!.plus(1.0f)
                player.trySetCadence(newCadence)
                binding.cadenceText.text = newCadence.roundToInt().toString()
            }
        })

        nextButton.setOnClickListener(View.OnClickListener {
            //...
        })

        nextButton.setOnLongClickListener(OnLongClickListener {
            val curSong = sessionPlayer.curSong
            if (curSong != null) {
                sessionPlayer.logEventOnCurrentSong(PlayEventType.SKIP)
                val endOffset = DataManager.shared.db.getEndOffsetForSongID(curSong)
                sessionPlayer.seekTo(endOffset - 3.0f)
            }
            true
        })

        binding.stopButton.setOnLongClickListener(OnLongClickListener {

            // stop playing
            DataManager.shared.sessionPlayer.stopPlaying()

            // replace this fragment with the loading fragment again
            val ft: FragmentTransaction = requireFragmentManager().beginTransaction()
            ft.replace(this.id, RunSessionChooserFragment())
            ft.commit()

            true
        })

        binding.volumeDown.setOnClickListener(View.OnClickListener {
            val thePlayer = DataManager.shared.sessionPlayer
            thePlayer.setVolumeLevel(thePlayer.curVolume - VOLUME_INCREMENT)
            updateVolume()
        })

        binding.volumeUp.setOnClickListener(View.OnClickListener {
            val thePlayer = DataManager.shared.sessionPlayer
            thePlayer.setVolumeLevel(thePlayer.curVolume + VOLUME_INCREMENT)
            updateVolume()
        })

        binding.morseToggleButton.setOnClickListener {
            if (player.morse.enabled) player.morse.stop() else player.morse.start(overSession = true)
            updateMorse()
        }

        binding.morseSlowerButton.setOnClickListener {
            player.morse.changeOverallSpeed(-1)
            updateMorse()
        }

        binding.morseFasterButton.setOnClickListener {
            player.morse.changeOverallSpeed(1)
            updateMorse()
        }

        // Update the label (in case there's already a session)
        updateNowPlaying()

        // Start 'er up (if it isn't already)
        startMeUp()

        // Fix up the volume label
        updateVolume()

        // Fix up the cadence label
        refreshCadenceDisplay()

        updateMorse()

        return root
    }

    private fun startMeUp() {
        val sessionPlayer = DataManager.shared.sessionPlayer
        if (!sessionPlayer.isCurrentlyPlayingSession() && _runSessionID != null) {
            sessionPlayer.playSession(
                SessionHelpers.runModeSession(_runSessionID!!)
            )
        }
    }

    private fun updateVolume() {
        val volLevel = DataManager.shared.sessionPlayer.curVolume
        binding.volumeText.text = "$volLevel%"
    }

    private fun updateMorse() {
        val morse = DataManager.shared.sessionPlayer.morse
        val state = if (morse.enabled) "on" else "off"
        binding.morseToggleButton.text = "Morse $state\n${morse.overallWpm} wpm"

        val color = if (morse.enabled) R.color.npc_green else R.color.npc_blue
        binding.morseToggleButton.backgroundTintList =
            ColorStateList.valueOf(ContextCompat.getColor(requireContext(), color))
    }

    private fun updateNowPlaying() {
        val sessionPlayer = DataManager.shared.sessionPlayer
        val db = DataManager.shared.db

        val songID = sessionPlayer.curSong
        if (songID != null) {
            binding.songTitleText.text = db.getTitleForSongID(songID)
            binding.songArtistText.text = db.getArtistForSongID(songID)
        }
    }

    private fun refreshCadenceDisplay() {
        val player = DataManager.shared.sessionPlayer
        val bpm = player.curCadence ?: Settings.defaultBPM
        binding.cadenceText.text = bpm.roundToInt().toString()
    }

    override fun onDestroyView() {
        DataManager.shared.sessionPlayer.removeObserver(_mediaNotifications!!)
        _mediaNotifications = null

        _binding = null

        super.onDestroyView()
    }

    private fun makeNotifications(): SessionPlayer.Notifications {
        var notifications = SessionPlayer.Notifications()

//        notifications.onSongStarted = { song: Song ->
////            Log.d("LIZARD", "SONG STARTED PLAYING FROM FRAGMENT " + song.filename)
//            textView.text = song.title + " " + song.artist + " " + song.album
//        }
//
        notifications.onPosChanged = { pos: Float ->
//            setPosInUI(pos)
        }

        notifications.onSongStarted = { song: SongID ->
            updateNowPlaying()
            refreshCadenceDisplay()
        }

        notifications.onStateChanged = { state: SessionPlayer.State ->
//            if (state == SessionPlayer.State.PLAYING) {
//                _playPauseButton.text = "Pause"
//            } else {
//                _playPauseButton.text = "Play"
//                if (state == SessionPlayer.State.STOPPED) {
//                    setPosInUI(0.0f)
//                }
//            }
        }

        return notifications
    }
}