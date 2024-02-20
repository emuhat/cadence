package com.theslarty.cadence.ui.song_editor

import android.app.AlertDialog
import android.content.DialogInterface
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.View.OnLongClickListener
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.id.SongID


private const val ARG_SONGID = "songid"

class SongEditCategoriesFragment : Fragment() {
    // TODO: Rename and change types of parameters
    private lateinit var _songID: SongID
    private lateinit var _checkboxLayout: LinearLayout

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


        val root = inflater.inflate(R.layout.fragment_song_edit_categories, container, false)

        val addButton = root.findViewById<Button>(R.id.add_category_button)
        addButton.setOnClickListener(View.OnClickListener {
            // Create an AlertDialog.Builder object
            val builder = AlertDialog.Builder(context)
            builder.setTitle("Create Category")

            val input = EditText(context)
            input.inputType = InputType.TYPE_CLASS_TEXT
            builder.setView(input)

            // Set up the buttons
            builder.setPositiveButton("OK", DialogInterface.OnClickListener { dialog, which ->
                val userInput = input.text.toString()
                DataManager.shared.db.addCategory(null, userInput)

                // Nuke and re-add all the checkboxes
                makeCheckboxes(true)
            })
            builder.setNegativeButton("Cancel",
                DialogInterface.OnClickListener { dialog, which -> dialog.cancel() })

            // Create and show the dialog
            val dialog: AlertDialog = builder.create()
            dialog.show()
        })

        _checkboxLayout = root.findViewById<LinearLayout>(R.id.info_categories_layout)
        makeCheckboxes(false)

        return root
    }

    private fun makeCheckboxes(nukeEm: Boolean) {

        if (nukeEm) {
            _checkboxLayout.removeAllViews()
        }

        val cats = DataManager.shared.db.getCategoriesForSong(_songID)
        for (cat in cats) {
            val cb = CheckBox(context)
            cb.text = cat.name
            cb.isChecked = cat.enabled
            _checkboxLayout.addView(cb)

            var parameter = cb.getLayoutParams() as LinearLayout.LayoutParams
            parameter.setMargins(
                30, 30, parameter.rightMargin, 30
            )

            cb.setOnCheckedChangeListener { compoundButton, b ->
                run {
                    DataManager.shared.db.enableCategoryForSong(_songID, cat.id, b)
                }
            }

            cb.setOnLongClickListener(OnLongClickListener {
                AlertDialog.Builder(getContext()).setTitle("Delete Category")
                    .setMessage("Remove ${cat.name}?")
                    .setPositiveButton("Remove", DialogInterface.OnClickListener { dialog, which ->
                        DataManager.shared.db.removeCategoryWithID(cat.id)
                        Toast.makeText(context, "Removed ${cat.name}", Toast.LENGTH_SHORT).show()
                        makeCheckboxes(true)
                    }).setNegativeButton("Cancel", null).show()
                true // Returning true to consume the long press event
            })

            cb.setLayoutParams(parameter)
        }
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
