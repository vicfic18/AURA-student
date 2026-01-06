package xyz.vicfic.awya.ui.home

import android.annotation.SuppressLint

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import xyz.vicfic.awya.ble.BleScannerManager

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    @SuppressLint("StaticFieldLeak") // Context is Application Context
    val bleScannerManager = BleScannerManager(application)
}