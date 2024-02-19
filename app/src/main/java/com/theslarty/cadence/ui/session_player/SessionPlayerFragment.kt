package com.theslarty.cadence.ui.session_player

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.View.OnLongClickListener
import android.view.ViewGroup
import android.widget.Button
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentTransaction
import androidx.lifecycle.ViewModelProvider
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.databinding.FragmentSessionPlayerBinding
import com.theslarty.cadence.media.Session
import com.theslarty.cadence.media.SessionPlayer
import com.theslarty.cadence.types.Settings
import kotlin.math.roundToInt


class SessionPlayerFragment : Fragment() {

    private var _binding: FragmentSessionPlayerBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {

        _binding = FragmentSessionPlayerBinding.inflate(inflater, container, false)
        val root: View = binding.root
        val playPauseButton: Button = binding.playPauseButton
        val nextButton: Button = binding.nextButton
        val titleText = binding.songTitleText
        val artistText = binding.songArtistText

        titleText.text = "Song Title!!!"
        artistText.text = "Artist Title!!!!"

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
//        sessionPlayer.addObserver(notifications)

        val player = DataManager.shared.sessionPlayer
        if (player.session != null && player.session!!.cadence != null) {
            binding.cadenceText.text = player.session!!.cadence!!.roundToInt().toString()
        } else {
            binding.cadenceText.text = Settings.defaultCadence.roundToInt().toString()
        }

        playPauseButton.setOnClickListener(View.OnClickListener {
            val player = DataManager.shared.sessionPlayer

            if (player.curState == SessionPlayer.State.PLAYING) {
                player.stopPlaying()
                return@OnClickListener
            } else {
                startMeUp()
            }
        })

        binding.cadenceMinusOneButton.setOnClickListener(View.OnClickListener {
            val player = DataManager.shared.sessionPlayer
            if (player.isCurrentlyPlayingSession() && player.session!!.cadence != null) {
                val newCadence = player.session!!.cadence!!.minus(1.0f)
                player.trySetCadence(newCadence)
                binding.cadenceText.text = newCadence.roundToInt().toString()
            }
        })

        binding.cadencePlusOneButton.setOnClickListener(View.OnClickListener {
            val player = DataManager.shared.sessionPlayer
            if (player.isCurrentlyPlayingSession() && player.session!!.cadence != null) {
                val newCadence = player.session!!.cadence!!.plus(1.0f)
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
            ft.replace(this.id, SessionStarterFragment())
            ft.commit()

            true
        })

        // Start 'er up (if it isn't already)
        startMeUp()

        return root
    }

    private fun startMeUp() {
        val sessionPlayer = DataManager.shared.sessionPlayer
        if (!sessionPlayer.isCurrentlyPlayingSession()) {
            sessionPlayer.playSession(Session.runModeSession(Settings.defaultCadence.roundToInt().toFloat()))
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}