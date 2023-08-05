package com.theslarty.ocho.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider

import android.widget.ArrayAdapter
import android.widget.ListView
import com.theslarty.ocho.MainActivity

import com.theslarty.ocho.databinding.FragmentHomeBinding

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null

    // This property is only valid between onCreateView and
    // onDestroyView.
    private val binding get() = _binding!!

    override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?
    ): View {
        val homeViewModel =
                ViewModelProvider(this).get(HomeViewModel::class.java)

        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        val root: View = binding.root

        val textView: TextView = binding.textHome
        val textView2: TextView = binding.textHome2


        homeViewModel.text.observe(viewLifecycleOwner) {
            textView.text = "suckit"
            textView2.text = "suckit2"
        }

        // use arrayadapter and define an array
        val arrayAdapter: ArrayAdapter<*>
        val users = arrayOf(
            "Virat Kohli", "Rohit Sharma", "Steve Smith",
            "Kane Williamson", "Ross Taylor"
        )

//        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1,listOf("car", "plane"))


        // access the listView from xml file
//        var mListView = binding.userlist
//        arrayAdapter = ArrayAdapter(this,
//            android.R.layout.textView, users)
//        mListView.adapter = arrayAdapter

        val context = context as MainActivity
//        val centerlist = resources.getStringArray(R.array.region1)

        val lv = binding.userlist //context.findViewById(android.R.id.userlist) as ListView
        val adapter = ArrayAdapter(context, android.R.layout.simple_list_item_1, users)
        lv.adapter = adapter


        return root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}