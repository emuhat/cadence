package com.theslarty.cadence.ui.other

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
import com.theslarty.cadence.ui.debug.HomeFragment

class OtherFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val root = inflater.inflate(R.layout.fragment_other, container, false)

        val tabs = root.findViewById<TabLayout>(R.id.tabs)
        tabs.tabMode = MODE_SCROLLABLE

        val pager = root.findViewById<ViewPager>(R.id.pager)
        pager.adapter = OtherPageAdapter(context, childFragmentManager)
        tabs.setupWithViewPager(pager)

        return root
    }
}

class OtherPageAdapter(ctx: Context?, mgr: FragmentManager) : FragmentPagerAdapter(mgr) {
    override fun getCount(): Int = 2

    override fun getItem(position: Int): Fragment = when (position) {
        0 -> SessionLogFragment()
        else -> HomeFragment()
    }

    override fun getPageTitle(position: Int): String = when (position) {
        0 -> "Session Log"
        else -> "Debug"
    }
}
