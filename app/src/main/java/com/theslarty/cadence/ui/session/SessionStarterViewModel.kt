package com.theslarty.cadence.ui.session_player

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel

class SessionStarterViewModel : ViewModel() {

    private val _text = MutableLiveData<String>().apply {
        value = "This is player Fragment"
    }
    val text: LiveData<String> = _text
}