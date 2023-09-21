package com.theslarty.ocho.ui

import android.util.Log
import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.theslarty.ocho.DataManager
import com.theslarty.ocho.Song

import com.theslarty.ocho.databinding.SongItemBinding

/**
 * [RecyclerView.Adapter] that can display a [PlaceholderItem].
 * TODO: Replace the implementation with code for your data type.
 */
class SongItemRecyclerViewAdapter(
    private val values: List<Song>
) : RecyclerView.Adapter<SongItemRecyclerViewAdapter.ViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {

        return ViewHolder(
            SongItemBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
        )
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val song = values[position]
        holder.idView.text = song.title
        holder.contentView.text = song.artist + " " + song.album
        holder.layout.setOnClickListener {
            Log.d("LIZARD", "Clicked!!! " + position)

            DataManager.shared.sessionPlayer.playSong(song)
        }
    }

    override fun getItemCount(): Int = values.size

    inner class ViewHolder(binding: SongItemBinding) : RecyclerView.ViewHolder(binding.root) {
        val layout: LinearLayout = binding.songItemLayout
        val idView: TextView = binding.itemNumber
        val contentView: TextView = binding.content

        override fun toString(): String {
            return super.toString() + " '" + contentView.text + "'"
        }
    }

}