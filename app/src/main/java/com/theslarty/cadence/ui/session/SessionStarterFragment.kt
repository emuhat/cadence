package com.theslarty.cadence.ui.session_player

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.View.OnLongClickListener
import android.view.ViewGroup
import android.widget.Button
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.databinding.FragmentSessionPlayerBinding
import com.theslarty.cadence.media.Session
import com.theslarty.cadence.media.SessionPlayer
import com.theslarty.cadence.types.Settings
import kotlin.math.roundToInt


class SessionStarterFragment : Fragment() {

    private var _binding: FragmentSessionPlayerBinding? = null
    private val binding get() = _binding!!

    private var _cadence: Int = Settings.defaultCadence.roundToInt()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val sessionStarterViewModel =
            ViewModelProvider(this).get(SessionStarterViewModel::class.java)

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

        binding.cadenceText.text = _cadence.toString()


        playPauseButton.setOnClickListener(View.OnClickListener {
            val player = DataManager.shared.sessionPlayer

            if (player.curState == SessionPlayer.State.PLAYING) {
                player.stopPlaying()
                return@OnClickListener
            } else {
                sessionPlayer.playSession(Session.runModeSession(_cadence.toFloat()))
            }
        })

        binding.cadenceMinusOneButton.setOnClickListener(View.OnClickListener {
            val player = DataManager.shared.sessionPlayer
            if (player.curState == SessionPlayer.State.PLAYING) {
                _cadence -= 1
                player.trySetCadence(_cadence.toFloat())
                binding.cadenceText.text = _cadence.toString()
            }
        })

        binding.cadencePlusOneButton.setOnClickListener(View.OnClickListener {
            val player = DataManager.shared.sessionPlayer
            if (player.curState == SessionPlayer.State.PLAYING) {
                _cadence += 1
                player.trySetCadence(_cadence.toFloat())
                binding.cadenceText.text = _cadence.toString()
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

        return root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}