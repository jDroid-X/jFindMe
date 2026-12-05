package com.jdroidx.jfindme.ui.management

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.jdroidx.jfindme.data.local.DatabaseHelper
import com.jdroidx.jfindme.data.local.tables.InboxMessageTable
import com.jdroidx.jfindme.data.local.tables.InboxMessageTable.InboxMessage
import java.util.concurrent.Executors

/**
 * ============================================================================
 * [Variables]          : _messages, _unreadCount, _activeFilter, dbExecutor
 * [Constants]          : None
 * [Dependencies]       : AndroidViewModel, DatabaseHelper, InboxMessageTable
 * [Integration Points] : InboxActivity, BottomNavTable
 * ============================================================================
 * 🧠 OOPS MVVM ViewModel for Unified Inbox (Messages & Notifications + Metadata)
 */
class InboxViewModel(application: Application) : AndroidViewModel(application) {

    private val dbHelper = DatabaseHelper.getInstance(application)
    private val dbExecutor = Executors.newSingleThreadExecutor()

    private val _messages = MutableLiveData<List<InboxMessage>>(emptyList())
    val messages: LiveData<List<InboxMessage>> = _messages

    private val _unreadCount = MutableLiveData(0)
    val unreadCount: LiveData<Int> = _unreadCount

    private val _activeFilter = MutableLiveData("ALL")
    val activeFilter: LiveData<String> = _activeFilter

    fun loadMessages(filter: String = _activeFilter.value ?: "ALL") {
        _activeFilter.postValue(filter)
        dbExecutor.execute {
            val db = dbHelper.writableDatabase
            InboxMessageTable.seedIfEmpty(db)
            val list = InboxMessageTable.getAll(db, filter)
            val unread = InboxMessageTable.getUnreadCount(db)
            _messages.postValue(list)
            _unreadCount.postValue(unread)
        }
    }

    fun markAsRead(id: Long) {
        dbExecutor.execute {
            InboxMessageTable.markAsRead(dbHelper.writableDatabase, id)
            loadMessages(_activeFilter.value ?: "ALL")
        }
    }

    fun markAllAsRead() {
        dbExecutor.execute {
            InboxMessageTable.markAllAsRead(dbHelper.writableDatabase)
            loadMessages(_activeFilter.value ?: "ALL")
        }
    }

    fun deleteMessage(id: Long) {
        dbExecutor.execute {
            InboxMessageTable.deleteById(dbHelper.writableDatabase, id)
            loadMessages(_activeFilter.value ?: "ALL")
        }
    }

    override fun onCleared() {
        super.onCleared()
        dbExecutor.shutdown()
    }
}
