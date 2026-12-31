package com.seppe.mobileterminal

import android.app.Application
import org.bouncycastle.jce.provider.BouncyCastleProvider
import java.security.Security

class TerminalApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Android ships a stripped-down BC provider; replace it with full BouncyCastle
        // so sshj supports modern SSH ciphers and Ed25519 keys.
        Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME)
        Security.insertProviderAt(BouncyCastleProvider(), 1)
    }
}
