package com.theslarty.cadence.ui.songs

import android.content.Context
import com.theslarty.cadence.R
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
import androidx.fragment.app.FragmentTransaction
import androidx.lifecycle.Lifecycle
import androidx.viewpager.widget.ViewPager
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayout.MODE_SCROLLABLE
import com.google.android.material.tabs.TabLayout.TabView
import com.theslarty.cadence.databinding.FragmentSongsBinding
import com.theslarty.cadence.ui.songlist.SongListFragment

private lateinit var _tabs: TabLayout
private lateinit var _pager: ViewPager


class SongsFragment : Fragment(), MenuProvider {

    private var _binding: FragmentSongsBinding? = null


    // This property is only valid between onCreateView and
    // onDestroyView.
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
//        val songsViewModel =
//                ViewModelProvider(this).get(SongsViewModel::class.java)

        _binding = FragmentSongsBinding.inflate(inflater, container, false)
        val root: View = binding.root

        _tabs = root.findViewById<TabLayout>(R.id.tabs)
        var tabs = _tabs!!
        tabs.setTabMode(MODE_SCROLLABLE)
        tabs.addTab(tabs.newTab().setText("All"));
        tabs.addTab(tabs.newTab().setText("Marked"));
        tabs.addTab(tabs.newTab().setText("New"));
        tabs.addTab(tabs.newTab().setText("Dupes"));
        tabs.addTab(tabs.newTab().setText("Ignored"));

        _pager = root.findViewById<ViewPager>(R.id.pager)

        // on below line creating a child fragment
        val childFragment: Fragment = SongListFragment()

        // on below line creating a fragment transaction and initializing it.

        // on below line creating a fragment transaction and initializing it.
        val transaction: FragmentTransaction = childFragmentManager.beginTransaction()

        // on below line replacing the fragment in child container with child fragment.

        // on below line replacing the fragment in child container with child fragment.
        transaction.replace(R.id.childFragmentContainer, childFragment).commit()
//        return view!!


        val menuHost: MenuHost = requireActivity()
        menuHost.addMenuProvider(this, viewLifecycleOwner, Lifecycle.State.RESUMED)


        var foo = SampleAdapter(getActivity(), getChildFragmentManager())
        _pager.adapter = foo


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

    init {
        this.ctxt = ctxt
    }

    override fun getCount(): Int {
        return 10
    }

    override fun getItem(position: Int): Fragment {
        return SongListFragment()
    }

    override fun getPageTitle(position: Int): String? {
        return "Suckit"
    }
}