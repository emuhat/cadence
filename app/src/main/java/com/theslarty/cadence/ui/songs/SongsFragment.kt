package com.theslarty.cadence.ui.songs

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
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
import com.theslarty.cadence.databinding.FragmentSongsBinding
import com.theslarty.cadence.types.SongFilter
import com.theslarty.cadence.ui.songlist.SongListFragment

private lateinit var _tabs: TabLayout
private lateinit var _pager: ViewPager


class SongsFragment : Fragment(), MenuProvider {

    class Thinger(title: String, songFilter: SongFilter) {
        var title = title
        var filter = songFilter
    }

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

        _pager.adapter = SampleAdapter(getActivity(), getChildFragmentManager())
        _tabs.setupWithViewPager(_pager)

        return root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
        menuInflater.inflate(R.menu.bottom_nav_menu, menu)
        // Do stuff...
    }

    override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
        // Do stuff...
        return false
    }
}

class SampleAdapter(ctxt: Context?, mgr: FragmentManager?) :
    FragmentPagerAdapter(mgr!!) {
    var ctxt: Context? = null
    private var _tabNames = tabNames()

    init {
        this.ctxt = ctxt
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
                SongsFragment.Thinger("New", SongFilter.NEW),
                SongsFragment.Thinger("Marked", SongFilter.MARKED),
                SongsFragment.Thinger("Active", SongFilter.ACTIVE),
                SongsFragment.Thinger("New Dupes", SongFilter.NEW_DUPES),
                SongsFragment.Thinger("Dupes", SongFilter.DUPES),
                SongsFragment.Thinger("Ignored", SongFilter.IGNORED),
                SongsFragment.Thinger("All", SongFilter.ALL)
            )
        }
    }
}