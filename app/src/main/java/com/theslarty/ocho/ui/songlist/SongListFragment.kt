package com.theslarty.ocho.ui.songlist

//import android.R

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.h6ah4i.android.widget.advrecyclerview.draggable.DraggableItemAdapter
import com.h6ah4i.android.widget.advrecyclerview.draggable.ItemDraggableRange
import com.h6ah4i.android.widget.advrecyclerview.draggable.RecyclerViewDragDropManager
import com.h6ah4i.android.widget.advrecyclerview.utils.AbstractDraggableItemViewHolder
import com.theslarty.ocho.DataManager
import com.theslarty.ocho.R
import com.theslarty.ocho.Song


interface OnListItemClickMessageListener {
    fun onItemClicked(message: String?)
}

/**
 * A fragment representing a list of Items.
 */
class SongListFragment : Fragment() {

//    private var columnCount = 1
//    private var SONG_ITEMS: MutableList<Song> = ArrayList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        val view = inflater.inflate(R.layout.song_list_fragment, container, false)

        val recyclerView: RecyclerView = view.findViewById(R.id.recycler_view)

        // Setup D&D feature and RecyclerView
        // Setup D&D feature and RecyclerView
        val dragMgr = RecyclerViewDragDropManager()

        dragMgr.setInitiateOnMove(false)
        dragMgr.setInitiateOnLongPress(true)

        recyclerView.layoutManager = LinearLayoutManager(activity)
        recyclerView.adapter = dragMgr.createWrappedAdapter(MyAdapter())

        dragMgr.attachRecyclerView(recyclerView)

        return view
    }

    override fun onStart() {
        super.onStart()

        Log.d("LIZARD", "onstart")
    }

    internal class MyItem(val id: Long, val text: String)

    internal class MyViewHolder(itemView: View) :
        AbstractDraggableItemViewHolder(itemView) {
        var textView: TextView
        var container: FrameLayout

        init {
            textView = itemView.findViewById(android.R.id.text1)
            container = itemView.findViewById(R.id.the_container)
        }
    }

    internal class MyAdapter : RecyclerView.Adapter<MyViewHolder>(),
        DraggableItemAdapter<MyViewHolder> {
        var mItems: MutableList<Song>

        init {
            setHasStableIds(true) // this is required for D&D feature.
            mItems = DataManager.shared.db.countSongs()
        }

        override fun getItemId(position: Int): Long {
            return mItems[position].id.toLong() // need to return stable (= not change even after reordered) value
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MyViewHolder {
            val v: View = LayoutInflater.from(parent.context)
                .inflate(R.layout.list_item_minimal, parent, false)
            return MyViewHolder(v)
        }

        override fun onBindViewHolder(holder: MyViewHolder, position: Int) {
            val item = mItems[position]
            holder.textView.text = item.title
            // mark as clickable
//            holder.itemView.setClickable(true);

            holder.container.setOnClickListener(View.OnClickListener {
                Log.d(
                    "LIZARD",
                    "Clicked $position"
                )
            })
        }

        override fun getItemCount(): Int {
            return mItems.size
        }

        override fun onMoveItem(fromPosition: Int, toPosition: Int) {
            val movedItem = mItems.removeAt(fromPosition)
            mItems.add(toPosition, movedItem)
        }

        override fun onCheckCanStartDrag(
            holder: MyViewHolder,
            position: Int,
            x: Int,
            y: Int,
        ): Boolean {
            return true
        }

        override fun onGetItemDraggableRange(
            holder: MyViewHolder,
            position: Int,
        ): ItemDraggableRange? {
            return null
        }

        override fun onCheckCanDrop(draggingPosition: Int, dropPosition: Int): Boolean {
            return true
        }

        override fun onItemDragStarted(position: Int) {}
        override fun onItemDragFinished(fromPosition: Int, toPosition: Int, result: Boolean) {}
    }

}