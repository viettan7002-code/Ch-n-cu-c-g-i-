package com.example.prefixblocker

import android.telecom.Call
import android.telecom.CallScreeningService

class PrefixCallScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        // Chỉ kiểm tra cuộc gọi đến
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val rawNumber = callDetails.handle?.schemeSpecificPart ?: ""
        // Chuẩn hóa số điện thoại: đổi +84 hoặc 84 ở đầu thành 0 để dễ so khớp đầu số VN
        val normalizedNumber = when {
            rawNumber.startsWith("+84") -> "0" + rawNumber.removePrefix("+84")
            rawNumber.startsWith("84") && rawNumber.length > 9 -> "0" + rawNumber.removePrefix("84")
            else -> rawNumber
        }

        val blockedPrefixes = StorageHelper.getPrefixes(this)
        val matchedPrefix = blockedPrefixes.find { prefix ->
            normalizedNumber.startsWith(prefix) || rawNumber.startsWith(prefix)
        }

        if (matchedPrefix != null) {
            // Lưu lịch sử và cộng dồn thống kê
            StorageHelper.recordBlockedCall(this, rawNumber, matchedPrefix)

            // Chặn ngay lập tức, không đổ chuông, không thông báo nhỡ
            val response = CallResponse.Builder()
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSkipCallLog(false)
                .setSkipNotification(true)
                .build()
            respondToCall(callDetails, response)
        } else {
            respondToCall(callDetails, CallResponse.Builder().build())
        }
    }
}
