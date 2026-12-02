package com.techwadh.stockfinderpro.feature.explore

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope

class SearchViewModel(application:Application):AndroidViewModel(application) {
    val session=SearchSession(application,viewModelScope)
}
