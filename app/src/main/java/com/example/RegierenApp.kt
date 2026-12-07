package com.example

import android.app.Application
import com.example.data.RegierenRepository
import com.example.data.local.RegierenDatabase
import com.example.data.remote.CloudflareWorkerClient

class RegierenApp : Application() {

  val database: RegierenDatabase by lazy { RegierenDatabase.getInstance(this) }
  val workerClient: CloudflareWorkerClient by lazy { CloudflareWorkerClient() }
  val repository: RegierenRepository by lazy {
    RegierenRepository(
      context = this,
      dao = database.regierenDao(),
      workerClient = workerClient,
    )
  }
}
