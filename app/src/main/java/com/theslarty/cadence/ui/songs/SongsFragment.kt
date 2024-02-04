package com.theslarty.cadence.ui.songs

import android.app.AlertDialog
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.MenuHost
import androidx.core.view.MenuProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentPagerAdapter
import androidx.lifecycle.Lifecycle
import androidx.viewpager.widget.ViewPager
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayout.MODE_SCROLLABLE
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.databinding.FragmentSongsBinding
import com.theslarty.cadence.types.SongFilter
import com.theslarty.cadence.ui.songedit.SongScanActivity
import com.theslarty.cadence.ui.songedit.TapBPMActivity
import com.theslarty.cadence.ui.songlist.SongListFragment

private lateinit var _tabs: TabLayout
private lateinit var _pager: ViewPager


class SongsFragment : Fragment(), MenuProvider {

    class Thinger(title: String, songFilter: SongFilter) {
        var title = title
        var filter = songFilter
    }

    private lateinit var _pageAdapter: PageAdapter

    private var _binding: FragmentSongsBinding? = null

    // This property is only valid between onCreateView and
    // onDestroyView.
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentSongsBinding.inflate(inflater, container, false)
        val root: View = binding.root


        _tabs = root.findViewById<TabLayout>(R.id.tabs)
        var tabs = _tabs!!
        tabs.setTabMode(MODE_SCROLLABLE)

        _pager = root.findViewById<ViewPager>(R.id.pager)

        val menuHost: MenuHost = requireActivity()
        menuHost.addMenuProvider(this, viewLifecycleOwner, Lifecycle.State.RESUMED)

        _pageAdapter = PageAdapter(getActivity(), getChildFragmentManager())
        _pager.adapter = _pageAdapter
        _tabs.setupWithViewPager(_pager)

        setHasOptionsMenu(true)

        return root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
        menuInflater.inflate(R.menu.songs_option_menu, menu)
    }

    override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
        return false
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.smart_delete_dupes) {
            smartDeleteDupes()
        }

        else if (item.itemId == R.id.scan_for_songs) {
            scanForSongs()
        }

        return true  // this line
    }

    private fun scanForSongs()
    {
        val myIntent = Intent(getContext(), SongScanActivity::class.java)
        startActivity(myIntent)
    }

    private fun smartDeleteDupes() {
        val db = DataManager.shared.db
        var deleteList = db.getSmartDeleteList()

        var builder = StringBuilder()
        builder.append("About to delete ${deleteList.size} songs:\n\n")
        for (c in deleteList) {
            val title = db.getTitleForSongID(c)
            val artist = db.getArtistForSongID(c)
            builder.append("$title - $artist\n")
        }


        AlertDialog.Builder(getActivity()).setTitle("Delete Songs")
            .setMessage(builder.toString())
            .setPositiveButton("Delete All", DialogInterface.OnClickListener { dialog, which ->
                val nFailed = DataManager.shared.db.deleteSongsFromList(deleteList)

                if (nFailed > 0) {
                    val toast = Toast.makeText(
                        context, "Failed to delete $nFailed songs!", Toast.LENGTH_SHORT
                    )
                    toast.show()
                }

                var page = _pageAdapter.getCurrentFragment() as SongListFragment
                page.refresh()
            }).setNegativeButton("Cancel", null).show()
    }

}

class PageAdapter(ctxt: Context?, mgr: FragmentManager?) : FragmentPagerAdapter(mgr!!) {
    private var _ctx: Context? = null
    private var _tabNames = tabNames()
    private var _currentFragment: Fragment? = null

    fun getCurrentFragment(): Fragment? {
        return _currentFragment
    }

    override fun setPrimaryItem(container: ViewGroup, position: Int, `object`: Any) {
        if (getCurrentFragment() !== `object`) {
            _currentFragment = `object` as Fragment
        }
        super.setPrimaryItem(container!!, position, `object`)
    }

    init {
        this._ctx = ctxt
    }

    override fun getCount(): Int {
        return _tabNames.size
    }

    override fun getItem(position: Int): Fragment {
        val fragment = SongListFragment()
        val bundle = Bundle()
        bundle.putSerializable("song_filter", _tabNames[position].filter)
        fragment.setArguments(bundle)
        return fragment
    }

    override fun getPageTitle(position: Int): String? {
        return _tabNames[position].title
    }

    companion object {
        fun tabNames(): List<SongsFragment.Thinger> {
            return listOf(
                SongsFragment.Thinger("Todo", SongFilter.TODO),
                SongsFragment.Thinger("Marked", SongFilter.MARKED),
                SongsFragment.Thinger("Active", SongFilter.ACTIVE),
                SongsFragment.Thinger("Dupes", SongFilter.DUPES),
                SongsFragment.Thinger("Ignored", SongFilter.IGNORED),
                SongsFragment.Thinger("All", SongFilter.ALL)
            )
        }
    }
}