package com.theslarty.cadence.ui.songs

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
import androidx.fragment.app.FragmentTransaction
import androidx.lifecycle.Lifecycle
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayout.MODE_SCROLLABLE
import com.google.android.material.tabs.TabLayout.TabView
import com.theslarty.cadence.databinding.FragmentSongsBinding
import com.theslarty.cadence.ui.songlist.SongListFragment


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

        var songsTab = root.findViewById<TabLayout>(R.id.tabs)
        songsTab.setTabMode(MODE_SCROLLABLE)
        songsTab.addTab(songsTab.newTab().setText("All"));
        songsTab.addTab(songsTab.newTab().setText("Marked"));
        songsTab.addTab(songsTab.newTab().setText("New"));
        songsTab.addTab(songsTab.newTab().setText("Dupes"));
        songsTab.addTab(songsTab.newTab().setText("Ignored"));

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