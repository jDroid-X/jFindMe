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
            setBackgroundColor(primaryColor)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Header (SSOT Unified Aligned Header + 3D Back Triangle + Mark Read + 3D '?')
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            applyUnifiedHeaderBar(this)
        }
        header.addView(UiArchitect.createBackTriangleButton(this, { finish() }, "Back"))

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleView = TextView(this).apply {
            text = "INBOX & ALERTS"
            UiArchitect.applyText(this@InboxActivity, this, "TEXT_HEADER")
            setTextColor(gradientOverlayText)
        }
        unreadSummaryText = TextView(this).apply {
            text = "0 unread"
            UiArchitect.applyText(this@InboxActivity, this, "TEXT_SUB")
            setTextColor(gradientOverlayText)
            alpha = 0.85f
        }
        titleCol.addView(titleView)
        titleCol.addView(unreadSummaryText)

        val markAllBtn = UiArchitect.createCapsuleChipButton(
            this, "Mark All Read", cardColor
        ) { viewModel.markAllAsRead() }
        header.addView(titleCol)
        header.addView(markAllBtn)
        UiArchitect.attachHeaderEndControls(this, header)
        root.addView(header)

        // Filter Chips
        val scrPad = UiArchitect.getScreenPaddingPx(this)
        val gapPx = UiArchitect.getSectionGapPx(this)
        val filterScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(scrPad, gapPx / 2, scrPad, gapPx / 2)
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
            setPadding(scrPad, gapPx / 2, scrPad, scrPad * 2)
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
        val cardPad = UiArchitect.getCardPaddingPx(this)
        val gapPx = UiArchitect.getSectionGapPx(this)
        filters.forEach { f ->
            val isSelected = f == active
            val chipBg = if (isSelected) gradientStart else cardColor
            val chipTxt = com.jdroidx.jfindme.ui.base.ThemeManager.getContrastTextColor(chipBg)
            val chip = TextView(this).apply {
                text = f.replace("_", " ")
                UiArchitect.applyText(this@InboxActivity, this, if (isSelected) "TEXT_LABEL" else "TEXT_SUB")
                setTextColor(chipTxt)
                setPadding(cardPad, gapPx / 2, cardPad, gapPx / 2)
                background = GradientDrawable().apply {
                    cornerRadius = UiArchitect.getResolvedRadius(this@InboxActivity, 20f)
                    setColor(chipBg)
                    if (!isSelected) {
                        UiArchitect.applyUnifiedCardStroke(this@InboxActivity, this, secondaryTextColor)
                    }
                }
                val lp = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = scale(8) }
                layoutParams = lp
                setOnClickListener { viewModel.loadMessages(f) }
            }
            filterContainer.addView(chip)
        }
    }

    private fun renderMessages(items: List<InboxMessage>) {
        listContainer.removeAllViews()
        if (items.isEmpty()) {
            listContainer.addView(
                UiArchitect.createEmptyStateCard(
                    this,
                    "No Messages",
                    "No messages in this category.",
                    android.R.drawable.ic_dialog_email,
                    null,
                    null
                )
            )
            return
        }
        items.forEach { msg -> listContainer.addView(createMessageCard(msg)) }
    }

    private fun createMessageCard(msg: InboxMessage): View {
        val accent = gradientStart
        val surface = if (msg.isRead) {
            cardColor
        } else {
            Color.argb(
                255,
                ((Color.red(cardColor) * 85 + Color.red(accent) * 15) / 100),
                ((Color.green(cardColor) * 85 + Color.green(accent) * 15) / 100),
                ((Color.blue(cardColor) * 85 + Color.blue(accent) * 15) / 100)
            )
        }
        val fgPrimary = com.jdroidx.jfindme.ui.base.ThemeManager.getContrastTextColor(surface)
        val fgSecondary = com.jdroidx.jfindme.ui.base.ThemeManager.getContrastSecondaryColor(surface)
        val cardPad = UiArchitect.getCardPaddingPx(this)
        val gapPx = UiArchitect.getSectionGapPx(this)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(cardPad, cardPad, cardPad, cardPad)
            background = GradientDrawable().apply {
                cornerRadius = UiArchitect.getResolvedRadius(this@InboxActivity, 18f)
                setColor(surface)
                val borderW = if (msg.isRead) UiArchitect.getSubtleBorderWidth(this@InboxActivity)
                else Math.max(2, UiArchitect.getUnifiedBorderWidth(this@InboxActivity))
                if (borderW > 0) {
                    setStroke(borderW, if (msg.isRead) fgSecondary else accent)
                }
            }
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = gapPx }
            layoutParams = lp
        }

        // Top Metadata Row: Type + Priority Badge + Timestamp
        val metaRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val isLightSurface = com.jdroidx.jfindme.ui.base.ThemeManager.isLightColor(surface)
        val priorityColor = when (msg.priority) {
            "HIGH" -> if (isLightSurface) "#B91C1C" else "#FCA5A5"
            "LOW" -> if (isLightSurface) "#1D4ED8" else "#93C5FD"
            else -> if (isLightSurface) "#B45309" else "#FCD34D"
        }
        val badge = TextView(this).apply {
            text = "${msg.priority} • ${msg.messageType}"
            UiArchitect.applyText(this@InboxActivity, this, "TEXT_MINI")
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(priorityColor))
        }
        val timeView = TextView(this).apply {
            text = timeFormat.format(Date(msg.createdAt))
            UiArchitect.applyText(this@InboxActivity, this, "TEXT_MINI")
            setTextColor(fgSecondary)
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        metaRow.addView(badge)
        metaRow.addView(timeView)
        card.addView(metaRow)

        // Title & Sender
        val titleView = TextView(this).apply {
            text = msg.title
            UiArchitect.applyText(this@InboxActivity, this, "TEXT_TITLE")
            setTextColor(fgPrimary)
            setPadding(0, scale(6), 0, scale(4))
        }
        val senderView = TextView(this).apply {
            text = "From: ${msg.senderName}"
            UiArchitect.applyText(this@InboxActivity, this, "TEXT_SUB")
            setTextColor(fgSecondary)
        }
        val bodyView = TextView(this).apply {
            text = msg.body
            UiArchitect.applyText(this@InboxActivity, this, "TEXT_BODY")
            setTextColor(fgPrimary)
            setPadding(0, scale(6), 0, scale(8))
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
                UiArchitect.applyText(this@InboxActivity, this, "TEXT_LABEL")
                setTextColor(if (isLightSurface) Color.parseColor("#1D4ED8") else Color.parseColor("#93C5FD"))
                setPadding(scale(12), scale(6), scale(12), scale(6))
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
                UiArchitect.applyText(this@InboxActivity, this, "TEXT_LABEL")
                setTextColor(if (isLightSurface) Color.parseColor("#047857") else Color.parseColor("#6EE7B7"))
                setPadding(scale(12), scale(6), scale(12), scale(6))
                setOnClickListener { viewModel.markAsRead(msg.id) }
            }
            actionRow.addView(readBtn)
        }
        val delBtn = TextView(this).apply {
            text = "Delete"
            UiArchitect.applyText(this@InboxActivity, this, "TEXT_LABEL")
            setTextColor(if (isLightSurface) Color.parseColor("#B91C1C") else Color.parseColor("#FCA5A5"))
            setPadding(scale(12), scale(6), 0, scale(6))
            setOnClickListener { viewModel.deleteMessage(msg.id) }
        }
        actionRow.addView(delBtn)
        card.addView(actionRow)

        return card
    }
}
