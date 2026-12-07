package com.example.stockopname

import android.app.Application
import com.example.stockopname.data.AppDatabase
import com.example.stockopname.data.Repository

class StockOpnameApp : Application() {
    val repository: Repository by lazy { Repository(AppDatabase.get(this)) }
}
