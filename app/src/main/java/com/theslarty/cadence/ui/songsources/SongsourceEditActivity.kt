package com.theslarty.cadence.ui.runsession_editor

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
import com.theslarty.cadence.types.category.Songsource
import com.theslarty.cadence.types.id.CategoryID
import com.theslarty.cadence.types.id.SongsourceID
import com.theslarty.cadence.types.songsource.SongsourceEntry
import com.theslarty.cadence.types.songsource.SongsourceEntryType


class SongsourceEditActivity : AppCompatActivity() {

    inner class DisplayedEntry(var index: Int, var displayText: String, var entry: SongsourceEntry) {}

    companion object {
        var SONGSOURCE_ID = "songsourceID"
    }

    private lateinit var _songsourceNameEdit: TextView
    private var _songsourceID: SongsourceID? = null
    private var _songsource: Songsource? = null
    private lateinit var _adapter: SongsourceEntryListAdapter
    private lateinit var _displayEntries: MutableList<DisplayedEntry>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_songsource_edit)

        if (intent.hasExtra(SONGSOURCE_ID)) {
            _songsourceID = SongsourceID(intent.getIntExtra(SONGSOURCE_ID, -1))
            _songsource = DataManager.shared.db.getSongsourceByID(_songsourceID!!)
        }

        supportActionBar!!.title = if (_songsourceID == null) "Create Songsource" else "Edit Songsource"

        _songsourceNameEdit = findViewById(R.id.songsource_name)

        if (_songsource != null) {
            _songsourceNameEdit.text = _songsource!!.name


        }

        loadItUp()

        val recyclerView: RecyclerView = findViewById(R.id.recycler_view)

        // Setup D&D feature and RecyclerView
        val dragMgr = RecyclerViewDragDropManager()

        dragMgr.setInitiateOnMove(false)
        dragMgr.setInitiateOnLongPress(true)

        recyclerView.layoutManager = LinearLayoutManager(this)

        _adapter = SongsourceEntryListAdapter()
        _adapter.setOnClickListener {
            if (it.entry.type == SongsourceEntryType.INCLUDED_CATEGORIES || it.entry.type == SongsourceEntryType.EXCLUDED_CATEGORIES) {
                launchCategoryIncludeExclude(
                    it.entry.type == SongsourceEntryType.EXCLUDED_CATEGORIES, it
                )
            }
        }

        val fab = findViewById<FloatingActionButton>(R.id.add_fab)
        fab.setOnClickListener(View.OnClickListener {
            val popup = PopupMenu(this, fab)
            val inflater: MenuInflater = popup.getMenuInflater()
            inflater.inflate(com.theslarty.cadence.R.menu.songsource_add_entry_menu, popup.getMenu())

            popup.setOnMenuItemClickListener { menuItem ->
                when (menuItem.itemId) {
                    R.id.add_everything -> {
                        addEverythingEntry()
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

        if (_songsourceID != null) {
            val entries = DataManager.shared.db.getEntriesForSongsource(_songsourceID!!)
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
                    data.getIntegerArrayListExtra(SongsourceEntryCategoryActivity.SELECTED_CATEGORIES)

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
                if (data.hasExtra(SongsourceEntryCategoryActivity.ENTRY_INDEX)) {

                    val entryIndex = data.getIntExtra(SongsourceEntryCategoryActivity.ENTRY_INDEX, -1)
                    Log.d("LIZARD", ">> editing $entryIndex")

                    val editIndex = findEntryWithIndex(entryIndex)
                    if (editIndex != null) {
                        _displayEntries[editIndex].entry.catList = catList
                    }
                }

                // We're adding
                else {
                    val excludeMode =
                        data.getBooleanExtra(SongsourceEntryCategoryActivity.EXCLUDE_MODE, false)
                    val type =
                        if (excludeMode) SongsourceEntryType.EXCLUDED_CATEGORIES else SongsourceEntryType.INCLUDED_CATEGORIES

                    Log.d("LIZARD", ">> adding new!! excludeMode = $excludeMode, type = $type")
                    addDisplayEntryToEnd(SongsourceEntry(type, catList))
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
            if (_songsourceID == null) R.menu.songsource_add_menu else R.menu.songsource_edit_menu, menu
        )
        return super.onCreateOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.save -> saveSongsource()
            R.id.delete -> maybeDeleteSongsource()
        }
        return super.onOptionsItemSelected(item)
    }

    private fun launchCategoryIncludeExclude(excludeMode: Boolean, entry: DisplayedEntry?) {
        val myIntent = Intent(this, SongsourceEntryCategoryActivity::class.java)

        val integerList = ArrayList<Int>()
        myIntent.putExtra(SongsourceEntryCategoryActivity.EXCLUDE_MODE, excludeMode)

        if (entry != null) {
            myIntent.putExtra(SongsourceEntryCategoryActivity.ENTRY_INDEX, entry.index)

            // Throw in all the categories we have
            for (cat in entry.entry.catList) {
                integerList.add(cat.value)
            }
        }

        myIntent.putIntegerArrayListExtra(
            SongsourceEntryCategoryActivity.SELECTED_CATEGORIES, integerList
        )

        this.startActivityForResult(myIntent, 0)
    }

    private fun addEverythingEntry() {
        addDisplayEntryToEnd(SongsourceEntry(SongsourceEntryType.EVERYTHING, listOf()))
        _adapter.notifyDataSetChanged()
    }

    private fun addDisplayEntryToEnd(entry: SongsourceEntry) {
        val text = when (entry.type) {
            SongsourceEntryType.EVERYTHING -> "All Songs"
            SongsourceEntryType.INCLUDED_CATEGORIES -> "${entry.catList.size} Included Categories"
            SongsourceEntryType.EXCLUDED_CATEGORIES -> "${entry.catList.size} Excluded Categories"
        }

        _displayEntries.add(DisplayedEntry(_displayEntries.size, text, entry))
    }

    private fun findEntryWithIndex(index: Int): Int? {
        for (i in 0 until _displayEntries.size) {
            if (_displayEntries[i].index == index) {
                return i
            }
        }
        return null // shouldn't happen
    }

    private fun maybeDeleteSongsource() {
        if (_songsourceID != null) {
            AlertDialog.Builder(this).setTitle("Delete").setMessage("Delete this songsource?")
                .setPositiveButton("Delete", { dialog, which ->
                    DataManager.shared.db.deleteSongsource(_songsourceID!!)
                    finish()
                }).setNegativeButton("Cancel", null).show()
        }
    }

    private fun saveSongsource() {

        // First make sure we have a name
        val name = _songsourceNameEdit.text.trim()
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

        val mutableEntryList = mutableListOf<SongsourceEntry>()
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

        // we're editing, so we already have a songsource
        if (_songsourceID != null) {
            db.updateSongsourceWithEntries(
                _songsourceID!!, _songsourceNameEdit.text.trim().toString(), mutableEntryList.toList()
            )
        } else {
            Log.d("LIZARD", "Making new songsource!!!")
            db.makeSongsourceWithEntries(
                _songsourceNameEdit.text.trim().toString(), mutableEntryList.toList()
            )
        }

        finish()
    }


    inner class SongsourceEntryViewHolder(itemView: View) :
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

    inner class SongsourceEntryListAdapter() : RecyclerView.Adapter<SongsourceEntryViewHolder>(),
        DraggableItemAdapter<SongsourceEntryViewHolder> {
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

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SongsourceEntryViewHolder {
            val v: View = LayoutInflater.from(parent.context)
                .inflate(R.layout.songsource_entry_list_item, parent, false)
            return SongsourceEntryViewHolder(v)
        }

        override fun onBindViewHolder(holder: SongsourceEntryViewHolder, position: Int) {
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
            holder: SongsourceEntryViewHolder,
            position: Int,
            x: Int,
            y: Int,
        ): Boolean {
            return true
        }

        override fun onGetItemDraggableRange(
            holder: SongsourceEntryViewHolder,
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
