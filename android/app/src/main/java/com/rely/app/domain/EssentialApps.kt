package com.rely.app.domain

/**
 * Safety net for essential apps (banking, UPI, wallets, authenticators, SMS, phone, maps)
 * that Rely must never block, overlay, or count against limits.
 */
object EssentialApps {
    val KNOWN_ESSENTIAL_PACKAGES: Set<String> = setOf(
        // UPI & Wallets (India & global)
        "com.google.android.apps.nbu.paisa.user", // Google Pay
        "com.phonepe.app",                        // PhonePe
        "net.one97.paytm",                        // Paytm
        "in.org.npci.upiapp",                     // BHIM
        "com.dreamplug.androidapp",               // CRED
        "com.mobikwik_new",                       // MobiKwik
        "com.freecharge.android",                 // FreeCharge
        "com.paypal.android.p2pmobile",           // PayPal
        // Banking (India & global)
        "com.csam.icici.bank.imobile",            // ICICI iMobile
        "com.sbi.lotusintouch",                   // SBI YONO
        "com.sbi.SBIFreedomPlus",                 // YONO Lite
        "com.snapwork.hdfc",                      // HDFC Bank
        "com.axis.mobile",                        // Axis Mobile
        "com.upi.axispay",                        // Axis Pay
        "com.msf.kbank.mobile",                   // Kotak
        "com.bobibanking.bobworld",               // Bank of Baroda bob World
        "com.canarabank.mobility",                // Canara ai1
        "com.unionbank.ecommerce.mobile.android", // Union Bank Vyom
        "com.idfcfirstbank.optimus",              // IDFC FIRST
        "com.indusind.indusmobile",               // IndusMobile
        "com.federalbank.fedmobile",              // FedMobile
        "com.yesbank",                            // YES Mobile
        "com.slice",                              // slice
        "com.jupiter.app",                        // Jupiter
        "com.fi.money",                           // Fi Money
        "com.InfrasoftTech.CentralBank",
        // Authenticators & Password Managers
        "com.google.android.apps.authenticator2",
        "com.azure.authenticator",
        "com.authy.authy",
        "com.duosecurity.duomobile",
        "com.agilebits.onepassword",
        "com.x8bit.bitwarden",
        "com.lastpass.lpandroid",
        "keepass2android.keepass2android",
        "com.dashlane",
        "com.nordpass.android.app.password.manager",
        "proton.android.pass",
        // Government, Identity & Samsung Security
        "com.digilocker.android",
        "in.gov.uidai.mAadhaarPlus",
        "com.nic.mparivahan",
        "in.gov.umang.negd.g2c",
        "com.samsung.android.authfw",
        "com.samsung.android.samsungpass",
        "com.samsung.android.spay",
        "com.samsung.android.knox.containercore",
        // Core communication & navigation
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.messaging",
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.google.android.apps.maps",
        "com.android.settings"
    )

    private val KEYWORDS = listOf(
        "bank",
        "pay",
        "upi",
        "wallet",
        "finance",
        "authenticator",
        "sms",
        "phone",
        "maps",
        "password",
        "vault",
        "knox",
        "aadhaar",
        "digilocker",
        "gov",
        "passport",
        "security",
        "biometric"
    )

    fun isSuggestedEssential(packageName: String, appLabel: String = ""): Boolean {
        if (packageName.isBlank()) return false
        if (packageName in KNOWN_ESSENTIAL_PACKAGES) return true
        val pkgLower = packageName.lowercase()
        val labelLower = appLabel.lowercase()
        return KEYWORDS.any { kw ->
            pkgLower.contains(kw) || labelLower.contains(kw)
        }
    }

    fun autoSuggestPackages(installedApps: List<InstalledAppInfo>): Set<String> {
        val suggested = KNOWN_ESSENTIAL_PACKAGES.toMutableSet()
        installedApps.forEach { app ->
            if (isSuggestedEssential(app.packageName, app.appName)) {
                suggested.add(app.packageName)
            }
        }
        return suggested
    }
}
