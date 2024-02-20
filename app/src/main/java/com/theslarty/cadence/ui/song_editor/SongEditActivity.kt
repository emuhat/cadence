package com.theslarty.cadence.ui.song_editor

import android.app.AlertDialog
import android.content.DialogInterface
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentStatePagerAdapter
import androidx.lifecycle.ViewModelProvider
import androidx.viewpager.widget.ViewPager
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.id.SongID


class SongEditActivity : AppCompatActivity() {

    private lateinit var _songID: SongID
    private lateinit var _tabsPagerAdapter: TabsPagerAdapter
    private lateinit var _viewPager: ViewPager
    private val _editData = SongEditData()
    private lateinit var _songEditData : SongEditViewModel

    inner class TabsPagerAdapter(fm: FragmentManager) : FragmentStatePagerAdapter(fm) {

        private val _tabNames = listOf("Edit", "Categories", "Info")

        override fun getCount(): Int = _tabNames.size

        override fun getPageTitle(position: Int): CharSequence {
            return _tabNames[position]
        }

        override fun getItem(position: Int): Fragment {
            return when (position) {
                0 -> SongEditMegaEditFragment.newInstance(_songID, _editData)
                1 -> SongEditCategoriesFragment.newInstance(_songID, _editData)
                2 -> SongEditInfoFragment.newInstance(_songID, _editData)
                else -> {
                    SongEditInfoFragment.newInstance(_songID, _editData)   // default to info
                }
            }
        }
    }

    private fun isPlayingFromHere(): Boolean {
//        var state = DataManager.shared.sessionPlayer.currentState
//        return (state != SessionPlayer.State.STOPPED && _mediaNotifications != null)
        return false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_song_edit)

        _songEditData = ViewModelProvider(this).get(SongEditViewModel::class.java)
        _songEditData.derp = "derply derp"

        _songID = SongID(intent.getIntExtra("songid", -1))
        val db = DataManager.shared.db
        val title = db.getTitleForSongID(_songID)
        supportActionBar!!.title = title

        _tabsPagerAdapter = TabsPagerAdapter(getSupportFragmentManager())
        _viewPager = findViewById(R.id.pager)
        _viewPager.adapter = _tabsPagerAdapter

    }


    override fun onDestroy() {
        DataManager.shared.sessionPlayer.apply {
            stopPlaying()
        }

        super.onDestroy()
    }


    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        super.onCreateOptionsMenu(menu)
        menuInflater.inflate(R.menu.songedit_option_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {

            R.id.forget_song -> {
                AlertDialog.Builder(this).setTitle("Forget Song")
                    .setMessage("Are you sure you want to forget this song?")
                    .setPositiveButton("Forget", DialogInterface.OnClickListener { dialog, which ->
                        val wasForgotten = DataManager.shared.db.forgetSong(_songID)

                        val toast = Toast.makeText(
                            this, "Successfully forgot song.", Toast.LENGTH_SHORT
                        )
                        toast.show()
                        finish()

                    }).setNegativeButton("Cancel", null).show()

                return true;
            }

            R.id.delete_song -> {
                AlertDialog.Builder(this).setTitle("Delete Song")
                    .setMessage("Are you sure you want to delete this song?")
                    .setPositiveButton("Delete", DialogInterface.OnClickListener { dialog, which ->
                        val wasDeleted = DataManager.shared.db.deleteSong(_songID)

                        if (wasDeleted) {
                            val toast = Toast.makeText(
                                this, "Successfully deleted song.", Toast.LENGTH_SHORT
                            )
                            toast.show()
                            finish()
                        } else {
                            val toast =
                                Toast.makeText(this, "Could not delete song!", Toast.LENGTH_SHORT)
                            toast.show()
                        }

                    }).setNegativeButton("Cancel", null).show()

                return true;
            }

            else -> super.onOptionsItemSelected(item)
        }
    }
}
