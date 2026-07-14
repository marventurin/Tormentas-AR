package com.example.data

import kotlinx.coroutines.flow.Flow

class AlertRepository(private val alertDao: AlertDao) {
    val allAlerts: Flow<List<AlertEntity>> = alertDao.getAllAlerts()

    suspend fun insertAlert(alert: AlertEntity) {
        alertDao.insertAlert(alert)
    }

    suspend fun clearAllAlerts() {
        alertDao.clearAllAlerts()
    }
}
