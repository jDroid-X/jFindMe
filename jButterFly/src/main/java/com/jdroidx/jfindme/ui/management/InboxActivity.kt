package com.jdroidx.jfindme.ui.management

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import com.jdroidx.jfindme.data.local.tables.InboxMessageTable.InboxMessage
import com.jdroidx.jfindme.ui.base.BaseActivityJava
import com.jdroidx.jfindme.ui.base.UiArchitect
import com.jdroidx.jfindme.ui.map.MapActivity
import com.jdroidx.jfindme.ui.navigation.NavigationContracts
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ============================================================================
 * [Variables]          : viewModel, listContainer, filterContainer, unreadBadgeText
 * [Constants]          : FILTERS = ["ALL", "MEETING_POINT", "SOS", "GEOFENCE", "SYSTEM"]
 * [Dependencies]       : BaseActivityJava, InboxViewModel, UiArchitect, NavigationContracts
 * [Integration Points] : BottomNavTable (NAV_INBOX), MapActivity
 * ============================================================================
 * 📥 Unified Inbox Screen — Displays all received messages & notifications with metadata
 */
class InboxActivity : BaseActivityJava() {

    private lateinit var viewModel: InboxViewModel
    private lateinit var listContainer: LinearLayout
    private lateinit var filterContainer: LinearLayout
    private lateinit var unreadSummaryText: TextView

    private val filters = listOf("ALL", "MEETING_POINT", "SOS", "GEOFENCE", "SYSTEM")
    private val timeFormat = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())

    override fun createLayout(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F8FAFC"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(40, 48, 40, 28)
            setBackgroundColor(Color.WHITE)
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleView = TextView(this).apply {
            text = "Inbox & Alerts"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
        }
        unreadSummaryText = TextView(this).apply {
            text = "0 unread"
            textSize = 12f
            setTextColor(Color.parseColor("#64748B"))
        }
        titleCol.addView(titleView)
        titleCol.addView(unreadSummaryText)

        val markAllBtn = TextView(this).apply {
            text = "Mark All Read"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#2563EB"))
            setPadding(24, 14, 24, 14)
            setOnClickListener { viewModel.markAllAsRead() }
        }
        header.addView(titleCol)
        header.addView(markAllBtn)
        root.addView(header)

        // Filter Chips
        val filterScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(32, 16, 32, 16)
        }
        filterContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        filterScroll.addView(filterContainer)
        root.addView(filterScroll)

        // Message List
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 8, 32, 32)
        }
        scroll.addView(listContainer)
        root.addView(scroll)

        // Bottom Navigation Bar
        val bottomNav = UiArchitect.createBottomNav(
            this,
            arrayOf("NAV_NOTICE", "NAV_INBOX", "NAV_ALERT", "NAV_DEVICE", "NAV_ME"),
            "NAV_INBOX"
        )
        root.addView(bottomNav)
        return root
    }

    override fun setupLogic() {
        viewModel = ViewModelProvider(this)[InboxViewModel::class.java]

        viewModel.activeFilter.observe(this) { active -> renderFilters(active) }
        viewModel.unreadCount.observe(this) { count ->
            unreadSummaryText.text = "$count unread message(s)"
        }
        viewModel.messages.observe(this) { items -> renderMessages(items) }

        viewModel.loadMessages("ALL")
    }

    private fun renderFilters(active: String) {
        filterContainer.removeAllViews()
        filters.forEach { f ->
            val isSelected = f == active
            val chip = TextView(this).apply {
                text = f.replace("_", " ")
                textSize = 12f
                setTypeface(null, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (isSelected) Color.WHITE else Color.parseColor("#334155"))
                setPadding(28, 14, 28, 14)
                background = GradientDrawable().apply {
                    cornerRadius = 40f
                    setColor(if (isSelected) Color.parseColor("#2563EB") else Color.parseColor("#E2E8F0"))
                }
                val lp = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = 16 }
                layoutParams = lp
                setOnClickListener { viewModel.loadMessages(f) }
            }
            filterContainer.addView(chip)
        }
    }

    private fun renderMessages(items: List<InboxMessage>) {
        listContainer.removeAllViews()
        if (items.isEmpty()) {
            val empty = TextView(this).apply {
                text = "No messages in this category."
                textSize = 14f
                setTextColor(Color.parseColor("#64748B"))
                gravity = Gravity.CENTER
                setPadding(0, 120, 0, 0)
            }
            listContainer.addView(empty)
            return
        }
        items.forEach { msg -> listContainer.addView(createMessageCard(msg)) }
    }

    private fun createMessageCard(msg: InboxMessage): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
            background = GradientDrawable().apply {
                cornerRadius = 24f
                setColor(if (msg.isRead) Color.WHITE else Color.parseColor("#EFF6FF"))
                setStroke(2, if (msg.isRead) Color.parseColor("#E2E8F0") else Color.parseColor("#93C5FD"))
            }
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 20 }
            layoutParams = lp
        }

        // Top Metadata Row: Type + Priority Badge + Timestamp
        val metaRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val priorityColor = when (msg.priority) {
            "HIGH" -> "#DC2626"
            "LOW" -> "#2563EB"
            else -> "#D97706"
        }
        val badge = TextView(this).apply {
            text = "${msg.priority} • ${msg.messageType}"
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(priorityColor))
        }
        val timeView = TextView(this).apply {
            text = timeFormat.format(Date(msg.createdAt))
            textSize = 11f
            setTextColor(Color.parseColor("#64748B"))
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        metaRow.addView(badge)
        metaRow.addView(timeView)
        card.addView(metaRow)

        // Title & Sender
        val titleView = TextView(this).apply {
            text = msg.title
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(0, 8, 0, 4)
        }
        val senderView = TextView(this).apply {
            text = "From: ${msg.senderName}"
            textSize = 12f
            setTextColor(Color.parseColor("#475569"))
        }
        val bodyView = TextView(this).apply {
            text = msg.body
            textSize = 13f
            setTextColor(Color.parseColor("#334155"))
            setPadding(0, 8, 0, 12)
        }
        card.addView(titleView)
        card.addView(senderView)
        card.addView(bodyView)

        // Action Row
        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        if (msg.targetLat != 0.0 || msg.targetLng != 0.0) {
            val mapBtn = TextView(this).apply {
                text = "View on Map"
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#2563EB"))
                setPadding(16, 8, 16, 8)
                setOnClickListener {
                    viewModel.markAsRead(msg.id)
                    startActivity(Intent(this@InboxActivity, MapActivity::class.java).apply {
                        putExtra(NavigationContracts.EXTRA_TARGET_LAT, msg.targetLat)
                        putExtra(NavigationContracts.EXTRA_TARGET_LNG, msg.targetLng)
                        addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                    })
                }
            }
            actionRow.addView(mapBtn)
        }
        if (!msg.isRead) {
            val readBtn = TextView(this).apply {
                text = "Mark Read"
                textSize = 12f
                setTextColor(Color.parseColor("#059669"))
                setPadding(16, 8, 16, 8)
                setOnClickListener { viewModel.markAsRead(msg.id) }
            }
            actionRow.addView(readBtn)
        }
        val delBtn = TextView(this).apply {
            text = "Delete"
            textSize = 12f
            setTextColor(Color.parseColor("#DC2626"))
            setPadding(16, 8, 0, 8)
            setOnClickListener { viewModel.deleteMessage(msg.id) }
        }
        actionRow.addView(delBtn)
        card.addView(actionRow)

        return card
    }
}
