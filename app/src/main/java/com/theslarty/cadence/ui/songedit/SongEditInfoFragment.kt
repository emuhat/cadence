package com.theslarty.cadence.ui.songedit

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.SongID

private const val ARG_SONGID = "songid"

class SongEditInfoFragment : Fragment() {
    // TODO: Rename and change types of parameters
    private lateinit var _songID: SongID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            _songID = SongID(it.getInt(ARG_SONGID))
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        val root = inflater.inflate(R.layout.fragment_song_edit_info, container, false)

        val db = DataManager.shared.db

        root.findViewById<TextView>(R.id.text_artist).text = "Artist: " + db.getArtistForSongID(_songID)
        root.findViewById<TextView>(R.id.text_song_id).text = "SongID: " + _songID.value.toString()


        return root
    }

    companion object {
        @JvmStatic
        fun newInstance(songID: SongID) = SongEditInfoFragment().apply {
            arguments = Bundle().apply {
                putInt(ARG_SONGID, songID.value)
            }
        }
    }
}