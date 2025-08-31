package com.clint.smsapplication

data class SMSMessage(
    val id: Int,
    val userId: String,
    val datetime: String,
    val message: String,
    val number: String,
    val sentStatus: String,
    val sentDateTime: String
)
data class UnsentSMS(
    val id: Int,
    val number: String,
    val message: String,
    val status: String

)
