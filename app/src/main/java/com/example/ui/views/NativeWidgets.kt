package com.example.ui.views

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

fun textView(
    context: Context,
    text: CharSequence,
    color: Int,
    sizeSp: Float = 16f,
    bold: Boolean = false
): TextView = TextView(context).apply {
    this.text = text
    textSize = sizeSp
    setTextColor(color)
    if (bold) setTypeface(typeface, Typeface.BOLD)
    setPadding(context.dp(8), context.dp(4), context.dp(8), context.dp(4))
}

fun actionButton(
    context: Context,
    text: String,
    background: Int,
    textColor: Int,
    onClick: (View) -> Unit
): Button = Button(context).apply {
    this.text = text
    setTextColor(textColor)
    setBackgroundColor(background)
    setOnClickListener(onClick)
    minHeight = context.dp(44)
}

fun inputField(
    context: Context,
    hint: String,
    initial: String,
    inputType: Int = InputTypes.TEXT,
    singleLine: Boolean = true,
    onChange: (String) -> Unit
): EditText = EditText(context).apply {
    this.hint = hint
    this.inputType = inputType
    setSingleLine(singleLine)
    if (text.toString() != initial) {
        setText(initial)
        setSelection(initial.length)
    }
    addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
        override fun afterTextChanged(s: Editable?) {
            onChange(s?.toString().orEmpty())
        }
    })
    setPadding(context.dp(12), context.dp(10), context.dp(12), context.dp(10))
}

object InputTypes {
    const val TEXT = android.text.InputType.TYPE_CLASS_TEXT
    const val PHONE = android.text.InputType.TYPE_CLASS_PHONE
    const val NUMBER = android.text.InputType.TYPE_CLASS_NUMBER
    const val TEXT_MULTI_LINE = android.text.InputType.TYPE_CLASS_TEXT or
        android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
}

fun verticalLayout(context: Context, padding: Int = 12): LinearLayout = LinearLayout(context).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(context.dp(padding), context.dp(padding), context.dp(padding), context.dp(padding))
}

fun horizontalLayout(context: Context, padding: Int = 4): LinearLayout = LinearLayout(context).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    setPadding(context.dp(padding), context.dp(padding), context.dp(padding), context.dp(padding))
}

fun scrollContainer(context: Context, content: View, background: Int): ScrollView = ScrollView(context).apply {
    addView(content, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    isFillViewport = true
    setBackgroundColor(background)
}

fun switchRow(
    context: Context,
    title: String,
    checked: Boolean,
    textColor: Int,
    enabled: Boolean = true,
    onChecked: (Boolean) -> Unit
): LinearLayout {
    val row = horizontalLayout(context, 8)
    val label = textView(context, title, textColor, 15f)
    label.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    val toggle = Switch(context).apply {
        isChecked = checked
        isEnabled = enabled
        setOnCheckedChangeListener { _, isChecked -> onChecked(isChecked) }
    }
    row.addView(label)
    row.addView(toggle)
    return row
}

fun horizontalRule(context: Context, color: Int): View = View(context).apply {
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(1))
    setBackgroundColor(color)
    setPadding(0, context.dp(4), 0, context.dp(4))
}

fun roundedBackground(context: Context, color: Int, radiusDp: Int): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = context.dp(radiusDp).toFloat()
    }
