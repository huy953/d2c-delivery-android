package com.example.drinkapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.drinkapp.R

@Composable
fun LoginScreen(
    isLoading: Boolean = false,
    serverError: String? = null,
    onClearError: () -> Unit = {},
    onLogin: (username: String, password: String) -> Unit = { _, _ -> },
    onRegister: (username: String, password: String, fullName: String, phone: String, address: String) -> Unit = { _, _, _, _, _ -> }
) {
    var isRegisterMode by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf("") }

    val displayError = localError.ifBlank { serverError.orEmpty() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = CardSurface,
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .padding(vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_coffee),
                    contentDescription = "Logo Coffee Shop",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(CreamBackground)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = if (isRegisterMode) "Đăng ký tài khoản" else "Coffee Shop",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CoffeeDark
                )

                Spacer(modifier = Modifier.height(20.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        localError = ""
                        onClearError()
                    },
                    label = { Text("Tên đăng nhập") },
                    placeholder = { Text("VD: khach hoặc barista") },
                    leadingIcon = {
                        Icon(Icons.Default.Person, contentDescription = null, tint = CoffeeMuted)
                    },
                    singleLine = true,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CoffeePrimary,
                        focusedLabelColor = CoffeePrimary,
                        cursorColor = CoffeePrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        localError = ""
                        onClearError()
                    },
                    label = { Text("Mật khẩu") },
                    placeholder = { Text("Nhập mật khẩu (tối thiểu 6 ký tự)") },
                    leadingIcon = {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = CoffeeMuted)
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CoffeePrimary,
                        focusedLabelColor = CoffeePrimary,
                        cursorColor = CoffeePrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (isRegisterMode) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = {
                            fullName = it
                            localError = ""
                            onClearError()
                        },
                        label = { Text("Họ và tên") },
                        placeholder = { Text("VD: Nguyễn Văn A") },
                        leadingIcon = {
                            Icon(Icons.Default.Badge, contentDescription = null, tint = CoffeeMuted)
                        },
                        singleLine = true,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CoffeePrimary,
                            focusedLabelColor = CoffeePrimary,
                            cursorColor = CoffeePrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Số điện thoại") },
                        placeholder = { Text("VD: 0901234567") },
                        leadingIcon = {
                            Icon(Icons.Default.Phone, contentDescription = null, tint = CoffeeMuted)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CoffeePrimary,
                            focusedLabelColor = CoffeePrimary,
                            cursorColor = CoffeePrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Địa chỉ giao hàng") },
                        placeholder = { Text("VD: 123 Lê Lợi, Q1") },
                        leadingIcon = {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = CoffeeMuted)
                        },
                        singleLine = true,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CoffeePrimary,
                            focusedLabelColor = CoffeePrimary,
                            cursorColor = CoffeePrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (displayError.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = displayError,
                        color = Color(0xFFD32F2F),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = {
                        if (isRegisterMode) {
                            when {
                                username.isBlank() -> localError = "Vui lòng nhập tên đăng nhập!"
                                password.length < 6 -> localError = "Mật khẩu phải có ít nhất 6 ký tự!"
                                fullName.isBlank() -> localError = "Vui lòng nhập họ và tên!"
                                else -> {
                                    localError = ""
                                    onRegister(username, password, fullName, phone, address)
                                }
                            }
                        } else {
                            when {
                                username.isBlank() -> localError = "Vui lòng nhập tên đăng nhập!"
                                password.isBlank() -> localError = "Vui lòng nhập mật khẩu!"
                                else -> {
                                    localError = ""
                                    onLogin(username, password)
                                }
                            }
                        }
                    },
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Text(
                            text = if (isRegisterMode) "Tạo tài khoản" else "Đăng nhập",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        isRegisterMode = !isRegisterMode
                        localError = ""
                        onClearError()
                    },
                    enabled = !isLoading,
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                    border = BorderStroke(1.5.dp, CoffeePrimary),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = if (isRegisterMode) "Đã có tài khoản? Đăng nhập" else "Đăng ký tài khoản khách",
                        color = CoffeePrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CreamBackground,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "💡 Tài khoản thử nghiệm:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeDark
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "• Barista: barista / 123456",
                            fontSize = 11.sp,
                            color = CoffeeMuted
                        )
                        Text(
                            text = "• Khách hàng: khach / 123456",
                            fontSize = 11.sp,
                            color = CoffeeMuted
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewLoginScreen() {
    LoginScreen()
}
