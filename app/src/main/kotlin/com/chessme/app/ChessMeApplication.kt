package com.chessme.app

import android.app.Application

class ChessMeApplication : Application() {
    lateinit var container: ChessMeAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = ChessMeAppContainer(this)
    }
}
