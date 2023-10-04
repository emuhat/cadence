package com.theslarty.cadence.ui.songlist

//import android.R

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentPagerAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager.widget.ViewPager
import com.google.android.material.tabs.TabLayout.TabView
import com.h6ah4i.android.widget.advrecyclerview.draggable.DraggableItemAdapter
import com.h6ah4i.android.widget.advrecyclerview.draggable.ItemDraggableRange
import com.h6ah4i.android.widget.advrecyclerview.draggable.RecyclerViewDragDropManager
import com.h6ah4i.android.widget.advrecyclerview.utils.AbstractDraggableItemViewHolder
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.Song
import com.theslarty.cadence.ui.songedit.SongEditActivity


class SongListFragment : Fragment() {

    private lateinit var _adapter: MyAdapter


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        val view = inflater.inflate(R.layout.fragment_song_list, container, false)

        val recyclerView: RecyclerView = view.findViewById(R.id.recycler_view)

        // Setup D&D feature and RecyclerView
        val dragMgr = RecyclerViewDragDropManager()

        dragMgr.setInitiateOnMove(false)
        dragMgr.setInitiateOnLongPress(true)

        recyclerView.layoutManager = LinearLayoutManager(activity)

        _adapter = MyAdapter()

        var context = activity
        _adapter.setOnClickListener {
            Log.d("LIZARD", "ONCLICK!!! YEHA!!!!")

            val myIntent = Intent(context, SongEditActivity::class.java)
            myIntent.putExtra("songid", it.id) //Optional parameters
            context!!.startActivity(myIntent)
        }

        recyclerView.adapter = dragMgr.createWrappedAdapter(_adapter)

        dragMgr.attachRecyclerView(recyclerView)



        return view
    }

    override fun onStart() {
        super.onStart()
    }

    internal class MyItem(val id: Long, val text: String)

    internal class MyViewHolder(itemView: View) :
        AbstractDraggableItemViewHolder(itemView) {
        var songName: TextView
        var songArtist: TextView
        var container: LinearLayout

        init {
            songName = itemView.findViewById(R.id.song_name)
            songArtist = itemView.findViewById(R.id.song_artist)
            container = itemView.findViewById(R.id.the_container)
        }
    }

    internal class MyAdapter : RecyclerView.Adapter<MyViewHolder>(),
        DraggableItemAdapter<MyViewHolder> {
        var mItems: MutableList<Song>
        private var _onClickListener: ((Song) -> Unit)? = null

        fun setOnClickListener(onClickListener: (Song) -> Unit) {
            _onClickListener = onClickListener
        }

        init {
            setHasStableIds(true) // this is required for D&D feature.
            mItems = DataManager.shared.db.getAllSongs()
        }

        override fun getItemId(position: Int): Long {
            return mItems[position].id.toLong() // need to return stable (= not change even after reordered) value
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MyViewHolder {
            val v: View = LayoutInflater.from(parent.context)
                .inflate(R.layout.song_list_item, parent, false)
            return MyViewHolder(v)
        }

        override fun onBindViewHolder(holder: MyViewHolder, position: Int) {
            val song = mItems[position]
            holder.songName.text = song.title
            holder.songArtist.text = song.artist

            holder.container.setOnClickListener(View.OnClickListener {
                if (_onClickListener != null) {
                    _onClickListener?.let { it(song) }
                }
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

