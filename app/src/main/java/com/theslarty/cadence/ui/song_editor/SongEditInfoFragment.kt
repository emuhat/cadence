package com.theslarty.cadence.ui.song_editor

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.id.SongID

private const val ARG_SONGID = "songid"

class SongEditInfoFragment : Fragment() {
    // TODO: Rename and change types of parameters
    private lateinit var _songID: SongID
    private lateinit var _songEditData: SongEditViewModel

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

        _songEditData = ViewModelProvider(requireActivity()).get(SongEditViewModel::class.java)

        val root = inflater.inflate(R.layout.fragment_song_edit_info, container, false)

        val db = DataManager.shared.db

        root.findViewById<TextView>(R.id.text_artist).text = "Artist: " + db.getArtistForSongID(_songID)
        root.findViewById<TextView>(R.id.text_song_id).text = _songEditData.derp  //"SongID: " + _songID.value.toString()


        return root
    }

    companion object {
        @JvmStatic
        fun newInstance(songID: SongID, songEditData: SongEditData) = SongEditInfoFragment().apply {
            arguments = Bundle().apply {
                putInt(ARG_SONGID, songID.value)
            }
        }
    }
}