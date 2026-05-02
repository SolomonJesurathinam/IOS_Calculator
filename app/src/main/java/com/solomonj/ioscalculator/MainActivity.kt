package com.solomonj.ioscalculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solomonj.ioscalculator.ui.theme.IOSCalculatorTheme
import java.net.HttpURLConnection
import java.net.URL
import java.text.DecimalFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            IOSCalculatorTheme(dynamicColor = false, darkTheme = true) {
                CalculatorApp()
            }
        }
    }
}

private enum class AppMode(val label: String) {
    Calculator("Calculator"),
    Convert("Convert")
}

private enum class ConvertType(val label: String) {
    Currency("Currency"),
    Length("Length"),
    Weight("Weight"),
    Temperature("Temp")
}

@Composable
private fun CalculatorApp() {
    var mode by rememberSaveable { mutableStateOf(AppMode.Calculator) }

    Surface(color = IosBlack, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 18.dp)
                .padding(top = 0.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (mode == AppMode.Calculator) {
                CalculatorScreen(
                    modifier = Modifier.weight(1f),
                    onOpenConvert = { mode = AppMode.Convert }
                )
            } else {
                ConverterScreen(
                    modifier = Modifier.weight(1f),
                    onOpenCalculator = { mode = AppMode.Calculator }
                )
            }
        }
    }
}

@Composable
private fun CalculatorHeader(selected: AppMode, onSelected: (AppMode) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "|||",
            color = IosOrange,
            fontSize = 32.sp,
            fontWeight = FontWeight.Light,
            modifier = Modifier
                .clip(CircleShape)
                .clickable {
                    onSelected(if (selected == AppMode.Calculator) AppMode.Convert else AppMode.Calculator)
                }
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
        Spacer(modifier = Modifier.weight(1f))
        ModeSwitch(selected = selected, onSelected = onSelected)
    }
}

@Composable
private fun ModeSwitch(selected: AppMode, onSelected: (AppMode) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth(0.58f)
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(IosDarkGray)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        AppMode.entries.forEach { mode ->
            val color by animateColorAsState(
                targetValue = if (selected == mode) IosOrange else Color.Transparent,
                label = "modeColor"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(20.dp))
                    .background(color)
                    .clickable { onSelected(mode) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = mode.label,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun CalculatorScreen(
    modifier: Modifier = Modifier,
    onOpenConvert: () -> Unit
) {
    var display by rememberSaveable { mutableStateOf("0") }
    var expression by rememberSaveable { mutableStateOf("") }
    var storedValue by rememberSaveable { mutableStateOf<Double?>(null) }
    var pendingOperation by rememberSaveable { mutableStateOf<String?>(null) }
    var startsNewNumber by rememberSaveable { mutableStateOf(true) }

    fun trimExpressionNumber(): String {
        val parts = expression.trimEnd().split(" ")
        return parts.dropLast(1).joinToString(" ").let { if (it.isBlank()) "" else "$it " }
    }

    fun replaceExpressionNumber(number: String) {
        expression = trimExpressionNumber() + number
    }

    fun inputDigit(digit: String) {
        display = when {
            startsNewNumber -> digit
            display == "0" -> digit
            display.length >= 24 -> display
            else -> display + digit
        }
        expression = if (startsNewNumber) {
            if (expression.contains(" = ")) digit else expression + digit
        } else {
            if (expression.isBlank()) display else trimExpressionNumber() + display
        }
        startsNewNumber = false
    }

    fun inputDecimal() {
        if (startsNewNumber) {
            display = "0."
            expression = if (expression.contains(" = ")) "0." else expression + "0."
            startsNewNumber = false
        } else if (!display.contains(".")) {
            display += "."
            replaceExpressionNumber(display)
        }
    }

    fun deleteLast() {
        if (expression.contains(" = ")) {
            expression = ""
            startsNewNumber = false
        } else if (startsNewNumber) {
            return
        }
        display = display.dropLast(1).ifEmpty { "0" }
        replaceExpressionNumber(display)
        startsNewNumber = display == "0"
    }

    fun calculate(left: Double, right: Double, operation: String): Double = when (operation) {
        "+" -> left + right
        "-" -> left - right
        "x" -> left * right
        "/" -> if (right == 0.0) {
            if (left < 0.0) Double.NEGATIVE_INFINITY else Double.POSITIVE_INFINITY
        } else {
            left / right
        }
        else -> right
    }

    fun applyOperation(operation: String) {
        val current = parseNumber(display)
        val next = storedValue?.let { value ->
            pendingOperation?.let { calculate(value, current, it) }
        } ?: current

        display = formatNumber(next)
        storedValue = next
        pendingOperation = operation
        expression = when {
            expression.isBlank() -> "${formatNumber(current)} $operation "
            expression.contains(" = ") -> "${formatNumber(current)} $operation "
            expression.trimEnd().lastOrNull()?.toString() in listOf("+", "-", "x", "/") ->
                expression.trimEnd().dropLast(1).trimEnd() + " $operation "
            else -> "$expression $operation "
        }
        startsNewNumber = true
    }

    fun handleKey(key: String) {
        when (key) {
            "AC" -> {
                display = "0"
                expression = ""
                storedValue = null
                pendingOperation = null
                startsNewNumber = true
            }
            "+/-" -> {
                display = formatNumber(parseNumber(display) * -1)
                replaceExpressionNumber(display)
            }
            "%" -> {
                display = formatNumber(parseNumber(display) / 100.0)
                replaceExpressionNumber(display)
            }
            "." -> inputDecimal()
            "=" -> {
                if (expression.contains(" = ")) return
                val current = parseNumber(display)
                val result = storedValue?.let { value ->
                    pendingOperation?.let { calculate(value, current, it) }
                } ?: current
                display = formatNumber(result)
                expression = if (expression.isBlank()) {
                    "${formatNumber(current)} = ${formatNumber(result)}"
                } else {
                    "${expression.trimEnd()} = ${formatNumber(result)}"
                }
                storedValue = null
                pendingOperation = null
                startsNewNumber = true
            }
            "+", "-", "x", "/" -> applyOperation(key)
            "calc" -> onOpenConvert()
            else -> inputDigit(key)
        }
    }

    val liveResult = storedValue?.let { left ->
        pendingOperation?.let { operation ->
            if (startsNewNumber) "" else formatNumber(calculate(left, parseNumber(display), operation))
        }
    }.orEmpty()

    val historyText = if (expression.contains(" = ")) {
        expression
    } else {
        liveResult
    }
    val primaryText = if (expression.contains(" = ")) display else expression.ifBlank { display }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Bottom
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .swipeLeftToDelete { deleteLast() },
            contentAlignment = Alignment.BottomEnd
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = historyText,
                    color = IosMutedText,
                    fontSize = displayFontSize(historyText, compact = true).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = primaryText,
                    color = Color.White,
                    fontSize = displayFontSize(primaryText).sp,
                    lineHeight = 78.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        val rows = listOf(
            listOf("AC", "+/-", "%", "/"),
            listOf("7", "8", "9", "x"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", "+"),
            listOf("calc", "0", ".", "=")
        )
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                row.forEach { key ->
                    CalculatorButton(
                        label = if (key == "calc") "▦" else key,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f),
                        color = when (key) {
                            "AC", "+/-", "%" -> IosLightGray
                            "/", "x", "-", "+", "=" -> IosOrange
                            else -> IosButtonGray
                        },
                        contentColor = if (key in listOf("AC", "+/-", "%")) Color.Black else Color.White,
                        onClick = { handleKey(key) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun CalculatorButton(
    label: String,
    modifier: Modifier,
    color: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(color)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = contentColor,
            fontSize = 30.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ConverterScreen(
    modifier: Modifier = Modifier,
    onOpenCalculator: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val rates = remember { mutableStateMapOf<String, Double>() }
    var type by rememberSaveable { mutableStateOf(ConvertType.Currency) }
    var amount by rememberSaveable { mutableStateOf("1") }
    var storedAmount by rememberSaveable { mutableStateOf<Double?>(null) }
    var pendingAmountOperation by rememberSaveable { mutableStateOf<String?>(null) }
    var startsNewAmount by rememberSaveable { mutableStateOf(true) }
    var fromUnit by rememberSaveable { mutableStateOf("USD") }
    var toUnit by rememberSaveable { mutableStateOf("INR") }
    var rateStatus by rememberSaveable { mutableStateOf("Live rates load automatically") }

    val units = unitsFor(type)
    LaunchedEffect(type) {
        fromUnit = units.first()
        toUnit = units.getOrElse(1) { units.first() }
    }

    fun refreshCurrency() {
        if (type != ConvertType.Currency) return
        scope.launch {
            rateStatus = "Updating rates..."
            runCatching { fetchCurrencyRates(fromUnit) }
                .onSuccess { latest ->
                    rates.clear()
                    rates.putAll(latest)
                    rateStatus = "Live rate from Frankfurter API"
                }
                .onFailure {
                    rateStatus = "Could not load live rate"
                }
        }
    }

    LaunchedEffect(type, fromUnit) {
        refreshCurrency()
    }

    fun inputAmountDigit(digit: String) {
        amount = when {
            startsNewAmount -> digit
            amount == "0" -> digit
            amount.length >= 24 -> amount
            else -> amount + digit
        }
        startsNewAmount = false
    }

    fun calculateAmount(left: Double, right: Double, operation: String): Double = when (operation) {
        "+" -> left + right
        "-" -> left - right
        "x" -> left * right
        "/" -> if (right == 0.0) {
            if (left < 0.0) Double.NEGATIVE_INFINITY else Double.POSITIVE_INFINITY
        } else {
            left / right
        }
        else -> right
    }

    fun applyAmountOperation(operation: String) {
        val current = parseNumber(amount)
        val next = storedAmount?.let { value ->
            pendingAmountOperation?.let { calculateAmount(value, current, it) }
        } ?: current
        amount = formatNumber(next)
        storedAmount = next
        pendingAmountOperation = operation
        startsNewAmount = true
    }

    fun deleteAmount() {
        if (startsNewAmount) {
            startsNewAmount = false
        }
        amount = amount.dropLast(1).ifEmpty { "0" }
        startsNewAmount = amount == "0"
    }

    fun handleAmountKey(key: String) {
        when (key) {
            "AC" -> {
                amount = "0"
                storedAmount = null
                pendingAmountOperation = null
                startsNewAmount = true
            }
            "+/-" -> amount = formatNumber(parseNumber(amount) * -1)
            "%" -> amount = formatNumber(parseNumber(amount) / 100.0)
            "." -> {
                if (startsNewAmount) {
                    amount = "0."
                    startsNewAmount = false
                } else if (!amount.contains(".")) {
                    amount += "."
                }
            }
            "=" -> {
                val current = parseNumber(amount)
                val result = storedAmount?.let { value ->
                    pendingAmountOperation?.let { calculateAmount(value, current, it) }
                } ?: current
                amount = formatNumber(result)
                storedAmount = null
                pendingAmountOperation = null
                startsNewAmount = true
            }
            "+", "-", "x", "/" -> applyAmountOperation(key)
            "calc" -> onOpenCalculator()
            else -> inputAmountDigit(key)
        }
    }

    val value = parseNumber(amount)
    val result = when (type) {
        ConvertType.Currency -> {
            val rate = if (fromUnit == toUnit) 1.0 else rates[toUnit]
            rate?.let { formatNumber(value * it) } ?: "--"
        }
        ConvertType.Length -> formatNumber(convertByFactor(value, fromUnit, toUnit, lengthFactors))
        ConvertType.Weight -> formatNumber(convertByFactor(value, fromUnit, toUnit, weightFactors))
        ConvertType.Temperature -> formatNumber(convertTemperature(value, fromUnit, toUnit))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.Bottom
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .swipeLeftToDelete { deleteAmount() },
            contentAlignment = Alignment.BottomCenter
        ) {
            InlineConversionDisplay(
                amount = amount,
                result = result,
                fromUnit = fromUnit,
                toUnit = toUnit,
                units = units,
                onFromUnitChange = { fromUnit = it },
                onToUnitChange = { toUnit = it },
                onSwap = {
                    val oldFrom = fromUnit
                    fromUnit = toUnit
                    toUnit = oldFrom
                }
            )
        }
        Text(
            text = if (type == ConvertType.Currency) rateStatus else "Converted locally",
            color = IosMutedText,
            fontSize = 12.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        ConverterNumberPad(onKey = ::handleAmountKey)
    }
}

@Composable
private fun TypeSelector(selected: ConvertType, onSelected: (ConvertType) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ConvertType.entries.forEach { type ->
            val selectedColor by animateColorAsState(
                targetValue = if (selected == type) IosOrange else IosDarkGray,
                label = "typeColor"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(selectedColor)
                    .clickable { onSelected(type) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = type.label,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun InlineConversionDisplay(
    amount: String,
    result: String,
    fromUnit: String,
    toUnit: String,
    units: List<String>,
    onFromUnitChange: (String) -> Unit,
    onToUnitChange: (String) -> Unit,
    onSwap: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Spacer(modifier = Modifier.weight(0.25f))
                    Text(
                        text = amount,
                        color = Color.White,
                        fontSize = converterFontSize(amount).sp,
                        lineHeight = 58.sp,
                        fontWeight = FontWeight.Light,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.weight(1f)
                    )
                    UnitMenu(selected = fromUnit, units = units, onSelected = onFromUnitChange)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(IosDivider)
                ) {}
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.weight(0.25f))
                    Text(
                        text = result,
                        color = IosSecondaryValue,
                        fontSize = converterFontSize(result, secondary = true).sp,
                        lineHeight = 54.sp,
                        fontWeight = FontWeight.Light,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.weight(1f)
                    )
                    UnitMenu(selected = toUnit, units = units, onSelected = onToUnitChange)
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .clip(CircleShape)
                    .clickable(onClick = onSwap)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "⇅",
                    color = IosOrange,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ConversionCard(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    unit: String,
    units: List<String>,
    onUnitChange: (String) -> Unit,
    readOnly: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(IosPanel)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = IosMutedText, fontSize = 14.sp)
            Text(
                text = value,
                color = Color.White,
                fontSize = if (value.length > 10) 30.sp else 42.sp,
                lineHeight = 46.sp,
                fontWeight = FontWeight.Light,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !readOnly) { onValueChange(value) }
            )
        }
        UnitMenu(selected = unit, units = units, onSelected = onUnitChange)
    }
}

@Composable
private fun SwapButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(IosOrange)
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "⇅",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ModePopup(
    modifier: Modifier = Modifier,
    onCalculator: () -> Unit,
    onConvert: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth(0.72f)
            .clip(RoundedCornerShape(24.dp))
            .background(IosPopup)
            .padding(vertical = 10.dp)
    ) {
        PopupRow(icon = "±", label = "Basic", highlighted = true, onClick = onCalculator)
        PopupRow(icon = "fx", label = "Scientific", onClick = onCalculator)
        PopupRow(icon = "↕", label = "Convert", onClick = onConvert)
    }
}

@Composable
private fun PopupRow(
    icon: String,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = icon,
            color = if (highlighted) IosOrange else Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth(0.25f)
        )
        Text(
            text = label,
            color = if (highlighted) IosOrange else Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun UnitMenu(selected: String, units: List<String>, onSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(IosButtonGray)
                .clickable { expanded = true }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text = selected, color = Color.White, fontWeight = FontWeight.Bold)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            units.forEach { unit ->
                DropdownMenuItem(
                    text = { Text(unit) },
                    onClick = {
                        expanded = false
                        onSelected(unit)
                    }
                )
            }
        }
    }
}

@Composable
private fun ConverterNumberPad(onKey: (String) -> Unit) {
    val rows = listOf(
        listOf("AC", "+/-", "%", "/"),
        listOf("7", "8", "9", "x"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "+"),
        listOf("calc", "0", ".", "=")
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                row.forEach { key ->
                    CalculatorButton(
                        label = if (key == "calc") "▦" else key,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f),
                        color = when (key) {
                            "AC", "+/-", "%" -> IosFunctionGray
                            "/", "x", "-", "+", "=" -> IosOrange
                            else -> IosButtonGray
                        },
                        contentColor = Color.White,
                        onClick = { onKey(key) }
                    )
                }
            }
        }
    }
}

private suspend fun fetchCurrencyRates(base: String): Map<String, Double> = withContext(Dispatchers.IO) {
    val connection = URL("https://api.frankfurter.app/latest?from=$base").openConnection() as HttpURLConnection
    connection.connectTimeout = 8000
    connection.readTimeout = 8000
    connection.requestMethod = "GET"

    connection.inputStream.bufferedReader().use { reader ->
        val json = JSONObject(reader.readText())
        val rates = json.getJSONObject("rates")
        rates.keys().asSequence().associateWith { rates.getDouble(it) } + (base to 1.0)
    }.also {
        connection.disconnect()
    }
}

private fun unitsFor(type: ConvertType): List<String> = when (type) {
    ConvertType.Currency -> listOf(
        "USD", "INR", "EUR", "GBP", "JPY", "CAD", "AUD", "SGD", "CHF", "CNY",
        "HKD", "NZD", "SEK", "NOK", "DKK", "PLN", "CZK", "HUF", "RON", "BGN",
        "BRL", "MXN", "ZAR", "KRW", "IDR", "MYR", "PHP", "THB", "TRY", "ILS", "ISK"
    )
    ConvertType.Length -> listOf("m", "km", "cm", "in", "ft", "mi")
    ConvertType.Weight -> listOf("kg", "g", "lb", "oz")
    ConvertType.Temperature -> listOf("C", "F", "K")
}

private val lengthFactors = mapOf(
    "m" to 1.0,
    "km" to 1000.0,
    "cm" to 0.01,
    "in" to 0.0254,
    "ft" to 0.3048,
    "mi" to 1609.344
)

private val weightFactors = mapOf(
    "kg" to 1.0,
    "g" to 0.001,
    "lb" to 0.45359237,
    "oz" to 0.028349523125
)

private fun convertByFactor(value: Double, from: String, to: String, factors: Map<String, Double>): Double {
    val base = value * (factors[from] ?: 1.0)
    return base / (factors[to] ?: 1.0)
}

private fun convertTemperature(value: Double, from: String, to: String): Double {
    val celsius = when (from) {
        "F" -> (value - 32.0) * 5.0 / 9.0
        "K" -> value - 273.15
        else -> value
    }
    return when (to) {
        "F" -> celsius * 9.0 / 5.0 + 32.0
        "K" -> celsius + 273.15
        else -> celsius
    }
}

private fun formatNumber(value: Double): String {
    if (value.isNaN()) return "Error"
    if (value == Double.POSITIVE_INFINITY) return "∞"
    if (value == Double.NEGATIVE_INFINITY) return "-∞"
    val formatter = DecimalFormat("#,##0.########")
    return formatter.format(value)
}

private fun parseNumber(value: String): Double = when (value) {
    "∞" -> Double.POSITIVE_INFINITY
    "-∞" -> Double.NEGATIVE_INFINITY
    else -> value.replace(",", "").toDoubleOrNull() ?: 0.0
}

private fun Modifier.swipeLeftToDelete(onDelete: () -> Unit): Modifier = pointerInput(onDelete) {
    var dragTotal = 0f
    var deletedForGesture = false
    detectHorizontalDragGestures(
        onDragStart = {
            dragTotal = 0f
            deletedForGesture = false
        },
        onDragEnd = {
            dragTotal = 0f
            deletedForGesture = false
        },
        onDragCancel = {
            dragTotal = 0f
            deletedForGesture = false
        },
        onHorizontalDrag = { _, dragAmount ->
            dragTotal += dragAmount
            if (!deletedForGesture && dragTotal < -60f) {
                onDelete()
                deletedForGesture = true
            }
        }
    )
}

private fun displayFontSize(value: String, compact: Boolean = false): Int {
    val length = value.length
    val base = when {
        length <= 8 -> 76
        length <= 11 -> 60
        length <= 15 -> 46
        length <= 20 -> 36
        else -> 28
    }
    return if (compact) (base * 0.72f).toInt() else base
}

private fun converterFontSize(value: String, secondary: Boolean = false): Int {
    val length = value.length
    val base = when {
        length <= 6 -> 56
        length <= 9 -> 48
        length <= 12 -> 38
        length <= 16 -> 30
        length <= 22 -> 24
        else -> 20
    }
    return if (secondary) (base * 0.9f).toInt() else base
}

private val IosBlack = Color(0xFF000000)
private val IosPanel = Color(0xFF1C1C1E)
private val IosDarkGray = Color(0xFF2C2C2E)
private val IosButtonGray = Color(0xFF333333)
private val IosPopup = Color(0xFF1F1F21)
private val IosFunctionGray = Color(0xFF5F5F66)
private val IosLightGray = Color(0xFFA5A5A5)
private val IosOrange = Color(0xFFFF9F0A)
private val IosMutedText = Color(0xFF8E8E93)
private val IosDivider = Color(0xFF262629)
private val IosSecondaryValue = Color(0xFF77777D)

@Preview(showBackground = true)
@Composable
private fun CalculatorAppPreview() {
    IOSCalculatorTheme(dynamicColor = false, darkTheme = true) {
        CalculatorApp()
    }
}
