package com.theslarty.cadence.ui.songsources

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
import com.theslarty.cadence.types.song.SongFilter
import com.theslarty.cadence.ui.runsession_player.SongsourcesEditorFragment
import com.theslarty.cadence.ui.song_editor.SongScanActivity
import com.theslarty.cadence.ui.songlist.SongListFragment

private lateinit var _tabs: TabLayout
private lateinit var _pager: ViewPager


class SourcesContainerFragment : Fragment(), MenuProvider {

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
//        if (item.itemId == R.id.smart_delete_dupes) {
//            smartDeleteDupes()
//        }
//
//        else if (item.itemId == R.id.scan_for_songs) {
//            scanForSongs()
//        }

        return true  // this line
    }
}

class PageAdapter(ctxt: Context?, mgr: FragmentManager?) : FragmentPagerAdapter(mgr!!) {
    private var _ctx: Context? = null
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
        return 2
    }

    override fun getItem(position: Int): Fragment {
        return SongsourcesEditorFragment()
    }

    override fun getPageTitle(position: Int): String? {
        return if (position == 0) "Songsources" else "Playlists"
    }
}