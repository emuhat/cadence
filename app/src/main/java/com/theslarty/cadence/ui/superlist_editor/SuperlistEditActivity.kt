package com.theslarty.cadence.ui.superlist_editor

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.h6ah4i.android.widget.advrecyclerview.draggable.DraggableItemAdapter
import com.h6ah4i.android.widget.advrecyclerview.draggable.ItemDraggableRange
import com.h6ah4i.android.widget.advrecyclerview.draggable.RecyclerViewDragDropManager
import com.h6ah4i.android.widget.advrecyclerview.utils.AbstractDraggableItemViewHolder
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.category.Superlist
import com.theslarty.cadence.types.id.CategoryID
import com.theslarty.cadence.types.id.SuperlistID
import com.theslarty.cadence.types.superlist.SuperlistEntry
import com.theslarty.cadence.types.superlist.SuperlistEntryType


class SuperlistEditActivity : AppCompatActivity() {

    inner class DisplayedEntry(
        var index: Int,
        var displayText: String,
        var entry: SuperlistEntry,
    ) {}

    companion object {
        var SUPERLIST_ID = "superlistID"
    }

    private lateinit var _superlistNameEdit: TextView
    private var _superlistID: SuperlistID? = null
    private var _superlist: Superlist? = null
    private lateinit var _adapter: SuperlistEntryListAdapter
    private lateinit var _displayEntries: MutableList<DisplayedEntry>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_superlist_edit)

        if (intent.hasExtra(SUPERLIST_ID)) {
            _superlistID = SuperlistID(intent.getIntExtra(SUPERLIST_ID, -1))
            _superlist = DataManager.shared.db.getSuperlistByID(_superlistID!!)
        }

        supportActionBar!!.title =
            if (_superlistID == null) "Create Superlist" else "Edit Superlist"

        _superlistNameEdit = findViewById(R.id.superlist_name)

        if (_superlist != null) {
            _superlistNameEdit.text = _superlist!!.name
        }

        loadItUp()

        val recyclerView: RecyclerView = findViewById(R.id.recycler_view)

        // Setup D&D feature and RecyclerView
        val dragMgr = RecyclerViewDragDropManager()

        dragMgr.setInitiateOnMove(false)
        dragMgr.setInitiateOnLongPress(true)

        recyclerView.layoutManager = LinearLayoutManager(this)

        _adapter = SuperlistEntryListAdapter()
        _adapter.setOnClickListener { displayed ->
            if (displayed.entry.type == SuperlistEntryType.INCLUDED_CATEGORIES || displayed.entry.type == SuperlistEntryType.EXCLUDED_CATEGORIES) {
                launchCategoryIncludeExclude(
                    displayed.entry.type == SuperlistEntryType.EXCLUDED_CATEGORIES, displayed
                )
            } else if (displayed.entry.type == SuperlistEntryType.INCLUDED_PLAYLIST) {
                showPlaylistOptionsDialog(displayed.entry) {
                    displayed.displayText = entryLabel(displayed.entry)
                    _adapter.notifyDataSetChanged()
                }
            }
        }

        val fab = findViewById<FloatingActionButton>(R.id.add_fab)
        fab.setOnClickListener(View.OnClickListener {
            val popup = PopupMenu(this, fab)
            val inflater: MenuInflater = popup.getMenuInflater()
            inflater.inflate(com.theslarty.cadence.R.menu.superlist_add_entry_menu, popup.getMenu())

            popup.setOnMenuItemClickListener { menuItem ->
                when (menuItem.itemId) {
                    R.id.add_everything -> {
                        addEverythingEntry()
                        true // Return true to indicate the event has been consumed
                    }

                    R.id.add_playlist -> {
                        launchPlaylistChooser(null)
                        true // Return true to indicate the event has been consumed
                    }

                    R.id.add_included_category -> {
                        launchCategoryIncludeExclude(false, null)
                        true // Return true to indicate the event has been consumed
                    }

                    R.id.add_excluded_category -> {
                        launchCategoryIncludeExclude(true, null)
                        true // Return true to indicate the event has been consumed
                    }
                    // Add more cases for other menu items as needed
                    else -> false // Return false if you didn't handle the menu item
                }
            }

            popup.show()
        })

        recyclerView.adapter = dragMgr.createWrappedAdapter(_adapter)
        dragMgr.attachRecyclerView(recyclerView)
    }

    private fun loadItUp() {
        _displayEntries = mutableListOf()

        if (_superlistID != null) {
            val entries = DataManager.shared.db.getEntriesForSuperlist(_superlistID!!)
            for (entry in entries) {
                addDisplayEntryToEnd(entry)
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode == RESULT_OK) {
            if (data != null) {

                val returnedCatList =
                    data.getIntegerArrayListExtra(SuperlistEntryCategoryActivity.SELECTED_CATEGORIES)

                Log.d("LIZARD", "onActivityResult... cat list")
                var catList = listOf<CategoryID>()
                if (returnedCatList != null) {
                    val mutCatList = mutableListOf<CategoryID>()
                    for (id in returnedCatList) {
                        mutCatList.add(CategoryID(id))
                        Log.d("LIZARD", "   adding cat $id")
                    }
                    catList = mutCatList.toList()
                }

                // We're editing
                if (data.hasExtra(SuperlistEntryCategoryActivity.ENTRY_INDEX)) {

                    val entryIndex =
                        data.getIntExtra(SuperlistEntryCategoryActivity.ENTRY_INDEX, -1)
                    Log.d("LIZARD", ">> editing $entryIndex")

                    val editIndex = findEntryWithIndex(entryIndex)
                    if (editIndex != null) {
                        _displayEntries[editIndex].entry.catList = catList
                    }
                }

                // We're adding
                else {
                    val excludeMode =
                        data.getBooleanExtra(SuperlistEntryCategoryActivity.EXCLUDE_MODE, false)
                    val type =
                        if (excludeMode) SuperlistEntryType.EXCLUDED_CATEGORIES else SuperlistEntryType.INCLUDED_CATEGORIES

                    Log.d("LIZARD", ">> adding new!! excludeMode = $excludeMode, type = $type")
                    addDisplayEntryToEnd(SuperlistEntry(type, catList, null))
                }

                _adapter.notifyDataSetChanged()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(
            if (_superlistID == null) R.menu.superlist_add_menu else R.menu.superlist_edit_menu,
            menu
        )
        return super.onCreateOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.save -> saveSuperlist()
            R.id.delete -> maybeDeleteSuperlist()
        }
        return super.onOptionsItemSelected(item)
    }

    private fun launchCategoryIncludeExclude(excludeMode: Boolean, entry: DisplayedEntry?) {
        val myIntent = Intent(this, SuperlistEntryCategoryActivity::class.java)

        val integerList = ArrayList<Int>()
        myIntent.putExtra(SuperlistEntryCategoryActivity.EXCLUDE_MODE, excludeMode)

        if (entry != null) {
            myIntent.putExtra(SuperlistEntryCategoryActivity.ENTRY_INDEX, entry.index)

            // Throw in all the categories we have
            for (cat in entry.entry.catList) {
                integerList.add(cat.value)
            }
        }

        myIntent.putIntegerArrayListExtra(
            SuperlistEntryCategoryActivity.SELECTED_CATEGORIES, integerList
        )

        this.startActivityForResult(myIntent, 0)
    }

    private fun launchPlaylistChooser(entry: DisplayedEntry?) {
        val playlists = DataManager.shared.db.getAllPlaylists()
        val items = playlists.map { it.name }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Select a Playlist")
            .setItems(items) { dialog, which ->
                dialog.dismiss()

                val newEntry = SuperlistEntry(
                    SuperlistEntryType.INCLUDED_PLAYLIST, listOf(), playlists[which].id
                )
                showPlaylistOptionsDialog(newEntry) {
                    addDisplayEntryToEnd(newEntry)
                    _adapter.notifyDataSetChanged()
                }
            }
            .show()
    }

    private fun showPlaylistOptionsDialog(entry: SuperlistEntry, onConfirm: () -> Unit) {
        val view = LayoutInflater.from(this)
            .inflate(R.layout.dialog_playlist_entry_options, null)
        val shuffleBox = view.findViewById<CheckBox>(R.id.shuffle_checkbox)
        val loopBox = view.findViewById<CheckBox>(R.id.loop_checkbox)
        shuffleBox.isChecked = entry.shuffle
        loopBox.isChecked = entry.loop

        AlertDialog.Builder(this)
            .setTitle("Playlist options")
            .setView(view)
            .setPositiveButton("OK") { _, _ ->
                entry.shuffle = shuffleBox.isChecked
                entry.loop = loopBox.isChecked
                onConfirm()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }


    private fun addEverythingEntry() {
        addDisplayEntryToEnd(SuperlistEntry(SuperlistEntryType.EVERYTHING, listOf(), null))
        _adapter.notifyDataSetChanged()
    }

    private fun addDisplayEntryToEnd(entry: SuperlistEntry) {
        _displayEntries.add(DisplayedEntry(_displayEntries.size, entryLabel(entry), entry))
    }

    private fun entryLabel(entry: SuperlistEntry): String {
        return when (entry.type) {
            SuperlistEntryType.EVERYTHING -> "All Songs"
            SuperlistEntryType.INCLUDED_CATEGORIES -> "${entry.catList.size} Included Categories"
            SuperlistEntryType.EXCLUDED_CATEGORIES -> "${entry.catList.size} Excluded Categories"
            SuperlistEntryType.INCLUDED_PLAYLIST -> {
                val playlistName = entry.playlistID?.let {
                    DataManager.shared.db.getPlaylistNameByID(it)
                }
                val flags = mutableListOf<String>()
                if (entry.shuffle) flags.add("shuffle")
                if (entry.loop) flags.add("loop")
                val suffix = if (flags.isEmpty()) "" else " (${flags.joinToString(", ")})"
                "Included Playlist -- $playlistName$suffix"
            }
        }
    }

    private fun findEntryWithIndex(index: Int): Int? {
        for (i in 0 until _displayEntries.size) {
            if (_displayEntries[i].index == index) {
                return i
            }
        }
        return null // shouldn't happen
    }

    private fun maybeDeleteSuperlist() {
        if (_superlistID != null) {
            AlertDialog.Builder(this).setTitle("Delete").setMessage("Delete this superlist?")
                .setPositiveButton("Delete", { dialog, which ->
                    DataManager.shared.db.deleteSuperlist(_superlistID!!)
                    finish()
                }).setNegativeButton("Cancel", null).show()
        }
    }

    private fun saveSuperlist() {

        // First make sure we have a name
        val name = _superlistNameEdit.text.trim()
        if (name.isEmpty()) {
            Toast.makeText(this, "Need a name!!", Toast.LENGTH_LONG).show()
            return
        }

        // Then make sure we have some entries
        if (_displayEntries.isEmpty()) {
            Toast.makeText(this, "Need some entries!!", Toast.LENGTH_LONG).show()
            return
        }

        val db = DataManager.shared.db

        val mutableEntryList = mutableListOf<SuperlistEntry>()
        for (displayedEntry in _displayEntries) {
            mutableEntryList.add(displayedEntry.entry)
        }

        Log.d("LIZARD", "**************** save::: -- $name")
        for (e in _displayEntries) {
            Log.d(
                "LIZARD", "    index:${e.index} type:${e.displayText} num:${e.entry.catList.size}"
            )
        }
        Log.d("LIZARD", "****************")

        // we're editing, so we already have a superlist
        if (_superlistID != null) {
            db.updateSuperlistWithEntries(
                _superlistID!!, _superlistNameEdit.text.trim().toString(), mutableEntryList.toList()
            )
        } else {
            Log.d("LIZARD", "Making new superlist!!!")
            db.makeSuperlistWithEntries(
                _superlistNameEdit.text.trim().toString(), mutableEntryList.toList()
            )
        }

        finish()
    }

    inner class SuperlistEntryViewHolder(itemView: View) :
        AbstractDraggableItemViewHolder(itemView) {
        var songName: TextView
        var container: LinearLayout
        var deleteButton: Button

        init {
            songName = itemView.findViewById(R.id.song_name)
            container = itemView.findViewById(R.id.the_container)
            deleteButton = itemView.findViewById(R.id.delete)
        }
    }

    inner class SuperlistEntryListAdapter() : RecyclerView.Adapter<SuperlistEntryViewHolder>(),
        DraggableItemAdapter<SuperlistEntryViewHolder> {
        private var _onClickListener: ((DisplayedEntry) -> Unit)? = null

        fun setOnClickListener(onClickListener: (DisplayedEntry) -> Unit) {
            _onClickListener = onClickListener
        }

        init {
            setHasStableIds(true) // this is required for D&D feature.
        }

        override fun getItemId(position: Int): Long {
            return _displayEntries[position].index.toLong() // need to return stable (= not change even after reordered) value
        }

        override fun onCreateViewHolder(
            parent: ViewGroup,
            viewType: Int,
        ): SuperlistEntryViewHolder {
            val v: View = LayoutInflater.from(parent.context)
                .inflate(R.layout.superlist_entry_list_item, parent, false)
            return SuperlistEntryViewHolder(v)
        }

        override fun onBindViewHolder(holder: SuperlistEntryViewHolder, position: Int) {
            val dpl = _displayEntries[position]
            holder.songName.text = dpl.displayText

            holder.container.setOnClickListener({
                if (_onClickListener != null) {
                    _onClickListener?.let {
                        it(
                            dpl
                        )
                    }
                }
            })

            holder.deleteButton.setOnClickListener({
                val deleteIndex = findEntryWithIndex(dpl.index)
                if (deleteIndex != null) {
                    _displayEntries.removeAt(deleteIndex)
                    notifyDataSetChanged()
                }
            })
        }

        override fun getItemCount(): Int {
            return _displayEntries.size
        }

        override fun onMoveItem(fromPosition: Int, toPosition: Int) {
            val movedItem = _displayEntries.removeAt(fromPosition)
            _displayEntries.add(toPosition, movedItem)
        }

        override fun onCheckCanStartDrag(
            holder: SuperlistEntryViewHolder,
            position: Int,
            x: Int,
            y: Int,
        ): Boolean {
            return true
        }

        override fun onGetItemDraggableRange(
            holder: SuperlistEntryViewHolder,
            position: Int,
        ): ItemDraggableRange? {
            return null
        }

        override fun onCheckCanDrop(draggingPosition: Int, dropPosition: Int): Boolean {
            return true
        }

        override fun onItemDragStarted(position: Int) {}
        override fun onItemDragFinished(fromPosition: Int, toPosition: Int, result: Boolean) {
            Log.d("LIZARD", "Dragged from $fromPosition to $toPosition")
        }
    }
}
