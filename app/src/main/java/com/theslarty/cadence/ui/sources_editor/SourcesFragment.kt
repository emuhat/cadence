package com.theslarty.cadence.ui.sources_editor

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentPagerAdapter
import androidx.viewpager.widget.ViewPager
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayout.MODE_SCROLLABLE
import com.theslarty.cadence.R
import com.theslarty.cadence.databinding.FragmentSongsBinding
import com.theslarty.cadence.ui.playlist_editor.PlaylistsFragment
import com.theslarty.cadence.ui.superlist_editor.SuperlistsFragment

private lateinit var _tabs: TabLayout
private lateinit var _pager: ViewPager


class SourcesFragment : Fragment() {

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

        _pageAdapter = PageAdapter(getActivity(), getChildFragmentManager())
        _pager.adapter = _pageAdapter
        _tabs.setupWithViewPager(_pager)

        return root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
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
        return if (position == 0) SuperlistsFragment() else PlaylistsFragment()
    }

    override fun getPageTitle(position: Int): String? {
        return if (position == 0) "Superlists" else "Playlists"
    }
}