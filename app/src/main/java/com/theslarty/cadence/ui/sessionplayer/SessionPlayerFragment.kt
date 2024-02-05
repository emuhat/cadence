package com.theslarty.cadence.ui.session_player

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.databinding.FragmentSessionPlayerBinding
import com.theslarty.cadence.media.Session
import com.theslarty.cadence.media.SessionPlayer
import com.theslarty.cadence.types.SongID

class SessionPlayerFragment : Fragment() {

    private var _binding: FragmentSessionPlayerBinding? = null

    // This property is only valid between onCreateView and
    // onDestroyView.
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val sessionPlayerViewModel =
            ViewModelProvider(this).get(SessionPlayerViewModel::class.java)

        _binding = FragmentSessionPlayerBinding.inflate(inflater, container, false)
        val root: View = binding.root
        val playPauseButton: Button = binding.playPauseButton

        val textView: TextView = binding.textSessionPlayer
        sessionPlayerViewModel.text.observe(viewLifecycleOwner) {
            textView.text = it
        }

        var notifications = SessionPlayer.Notifications()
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
        var sessionPlayer = DataManager.shared.sessionPlayer
        sessionPlayer.addObserver(notifications)


        playPauseButton.setOnClickListener(View.OnClickListener {
//            var db = DataManager.shared.db
//            var player = DataManager.shared.sessionPlayer
//
//            if (player.curState == SessionPlayer.State.PLAYING) {
//                player.stopPlaying()
//                return@OnClickListener
//            }
//
//            val fromSongID = db.randomActiveSong() //SongID(72)
//            val toSongID = db.randomActiveSong() // SongID(358)
//
//            if (fromSongID != null && toSongID != null) {
//                sessionPlayer.playSession(Session.awesomeDemoSession(fromSongID, toSongID))
//            }

//
//            var id = SongID(54) //db.randomSong()
//
//            if (id != null) {
//                val session = Session.singleSongSessionWithOptions(id)
//                sessionPlayer.playSession(session)
//            } else {
//                val toast = Toast.makeText(context, "No Song!", Toast.LENGTH_SHORT) // in Activity
//                toast.show()
//            }
        })


        return root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}