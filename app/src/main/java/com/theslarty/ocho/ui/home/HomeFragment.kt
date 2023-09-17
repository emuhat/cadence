package com.theslarty.ocho.ui.home

import android.R.attr.button
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.theslarty.ocho.MainActivity
import com.theslarty.ocho.databinding.FragmentHomeBinding
import android.os.Environment

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null

    private var _items = mutableListOf<String>()

    // This property is only valid between onCreateView and
    // onDestroyView.
    private val binding get() = _binding!!

    override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?): View {

        val homeViewModel =
                ViewModelProvider(this).get(HomeViewModel::class.java)

        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        val root: View = binding.root

        val textView: TextView = binding.textHome
        val textView2: TextView = binding.textHome2
        val derpButton: Button = binding.derpButton

        val context = context as MainActivity

        derpButton.setOnClickListener(View.OnClickListener {
            // Code here executes on main thread after user presses button


            _items.add("four")

            var downloadFolder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)

            if (downloadFolder != null) {
                _items.add(downloadFolder.toString())
            };

            if (downloadFolder != null) {
                downloadFolder.walkTopDown().forEach {
                    println(it)
                    _items.add(it.toString())
                }
            }

            val lv = binding.userlist //context.findViewById(android.R.id.userlist) as ListView
            val adapter = ArrayAdapter(context, android.R.layout.simple_list_item_1, _items.toTypedArray())
            lv.adapter = adapter
        })


        homeViewModel.text.observe(viewLifecycleOwner) {
            textView.text = "suckit"
            textView2.text = "suckit2"
        }

        _items.add("one")
        _items.add("two")
        _items.add("three")



        val lv = binding.userlist //context.findViewById(android.R.id.userlist) as ListView
        val adapter = ArrayAdapter(context, android.R.layout.simple_list_item_1, _items.toTypedArray())
        lv.adapter = adapter

        return root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}