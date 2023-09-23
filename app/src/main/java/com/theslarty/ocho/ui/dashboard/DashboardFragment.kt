package com.theslarty.ocho.ui.dashboard

import com.theslarty.ocho.R
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentTransaction
import com.theslarty.ocho.databinding.FragmentDashboardBinding
import com.theslarty.ocho.ui.songlist.SongListFragment


class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null

    // This property is only valid between onCreateView and
    // onDestroyView.
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
//        val dashboardViewModel =
//                ViewModelProvider(this).get(DashboardViewModel::class.java)

        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        val root: View = binding.root

        val textView: TextView = binding.textDashboard
//        dashboardViewModel.text.observe(viewLifecycleOwner) {
//            textView.text = it
//        }

        textView.text = "man I hope we see this"

        // on below line creating a child fragment
        // on below line creating a child fragment
        val childFragment: Fragment = SongListFragment()

        // on below line creating a fragment transaction and initializing it.

        // on below line creating a fragment transaction and initializing it.
        val transaction: FragmentTransaction = childFragmentManager.beginTransaction()

        // on below line replacing the fragment in child container with child fragment.

        // on below line replacing the fragment in child container with child fragment.
        transaction.replace(R.id.childFragmentContainer, childFragment).commit()
//        return view!!


        return root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}