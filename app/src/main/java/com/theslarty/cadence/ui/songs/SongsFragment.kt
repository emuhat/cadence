package com.theslarty.cadence.ui.songs

import com.theslarty.cadence.R
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentTransaction
import com.theslarty.cadence.databinding.FragmentSongsBinding
import com.theslarty.cadence.ui.songlist.SongListFragment


class SongsFragment : Fragment() {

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