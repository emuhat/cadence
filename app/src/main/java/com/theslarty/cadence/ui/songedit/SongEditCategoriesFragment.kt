package com.theslarty.cadence.ui.songedit

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.theslarty.cadence.R
import com.theslarty.cadence.types.SongID


private const val ARG_SONGID = "songid"

class SongEditCategoriesFragment : Fragment() {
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

        val cats = listOf<String>("Christian", "Chill", "Background")

        val root = inflater.inflate(R.layout.fragment_song_edit_categories, container, false)

        val layout = root.findViewById<LinearLayout>(R.id.info_categories_layout)

        for (cat in cats) {
            val cb = CheckBox(context)
            cb.text = cat
            layout.addView(cb)

            var parameter = cb.getLayoutParams() as LinearLayout.LayoutParams
            parameter.setMargins(
                30, 30, parameter.rightMargin, 30
            )

            cb.setOnCheckedChangeListener({ compoundButton, b ->
                run {
                    Toast.makeText(context, "$cat $b", Toast.LENGTH_SHORT).show()

                }
            })

            cb.setLayoutParams(parameter)
        }

        return root
    }

    companion object {
        @JvmStatic
        fun newInstance(songID: SongID, songEditData: SongEditData) =
            SongEditCategoriesFragment().apply {
                arguments = Bundle().apply {
                    putInt(ARG_SONGID, songID.value)
                }
            }
    }
}
