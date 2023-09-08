package com.theslarty.ocho.ui.home

import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.theslarty.ocho.MainActivity
import com.theslarty.ocho.databinding.FragmentHomeBinding
import android.provider.MediaStore
import java.io.File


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

        val items = mutableListOf<String>()
        items.add("one")
        items.add("two")
        items.add("three")

        var downloadFolder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)


/
        if (downloadFolder != null) {
            items.add(downloadFolder.toString())
        };

        // use arrayadapter and define an array
        val arrayAdapter: ArrayAdapter<*>
        val context = context as MainActivity


        if (downloadFolder != null) {
            downloadFolder.walkTopDown().forEach {
                println(it)
                items.add(it.toString())
            }
        }

        val lv = binding.userlist //context.findViewById(android.R.id.userlist) as ListView
        val adapter = ArrayAdapter(context, android.R.layout.simple_list_item_1, items.toTypedArray())
        lv.adapter = adapter


        return root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}