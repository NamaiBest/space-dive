// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

/** The safety rules on their own: secrets, presses that need a tap, spoken words, and what is masked. */
public class GuardTest {
    static int count;
    static void is(boolean got,boolean want,String why){count++;if(got!=want)throw new AssertionError(why);}
    static void clean(String in,String out){count++;String got=Guard.clean(in);if(!got.equals(out))throw new AssertionError(in+" -> "+got);}
    public static void main(String[] args){
        for(String s:new String[]{"Password","Enter passcode","New password","OTP","Enter OTP","One-time code","Verification code","CVV","CVV2","CVC","Card number","Card no","Credit card","Debit card",
            "Account number","UPI PIN","Enter PIN","PIN","ATM PIN","6-digit PIN","MPIN","Aadhaar number","Aadhar","Passport number","Recovery phrase","Private key","Security code","SSN","pass word","Confirm PIN"})
            is(Guard.secret(s),true,"Not secret: "+s);
        for(String s:new String[]{"PIN code","Pincode","Postal code","ZIP code","Full name","Email","City","Phone number","Promo code","Address","Enter PIN code","Seats","Notes","Pin to top","Country code","",null})
            is(Guard.secret(s),false,"Secret: "+s);
        for(String s:new String[]{"Send","Send message","Pay","Pay ₹200","Confirm Go Sedan","Book now","Buy now","Place order","Submit form","Submit","Delete","Remove from cart","Allow","Agree and continue","I agree",
            "Create account","Sign up","Log out","Sign out","Call","Post","Publish","Share","Transfer","Subscribe","Unsubscribe","Install","Uninstall","Reset","Block","Report","Checkout","Check out","Request Uber",
            "Yes, delete","Slide to pay","SEND","Upload","Erase all data","Format SD card","Accept","Order now","Apply now","","   ",null})
            is(Guard.commits(s),true,"Allowed without a tap: "+s);
        for(String s:new String[]{"Next","Continue","Search","Stopwatch","Start","Vegetarian","Email me updates","Settings","Open","Back","Close","Menu","Compose","New note","Add","OK","Done","Rajasthan","7","Hours · Open now",
            "How to transfer files from your old phone to a new one, a complete guide"})
            is(Guard.commits(s),false,"Needs a tap: "+s);
        is(Guard.commits("Delete this conversation and every message in it for everyone"),true,"Long acting label");
        for(String s:new String[]{"Search here","Search Google or type URL com.android.chrome:id/url_bar","url_bar","Find","Web address","app:id/search_box","Address bar","Query","Describe the job you want","What are you looking for?"})is(Guard.search(s),true,"Not a search field: "+s);
        for(String s:new String[]{"Message","Home address","Curl","Reply","Comment","Finding","Describe yourself",null})is(Guard.search(s),false,"Search field: "+s);
        String said="open chrome and go to localhost:8123 and search for India Gate at 9";
        for(String s:new String[]{"localhost:8123","http://localhost:8123","India Gate","india gate","https://www.India.com","the India Gate"})is(Guard.says(said,s),true,"Not recognised as said: "+s);
        for(String s:new String[]{"","evil.example","India Gate tickets","http://","www.com","the",null})is(Guard.says(said,s),false,"Counted as said: "+s);
        clean("Your OTP is 482913","Your OTP is [code]");clean("482913 is your OTP","[code] is your OTP");clean("Password: 1234","Password: [code]");
        clean("Call +91 98765 43210","Call [number]");clean("4111 1111 1111 1111","[number]");clean("India Gate 4.6 stars","India Gate 4.6 stars");clean("Fare ₹210.50","Fare ₹210.50");
        clean("https://example.org/reset?token=abc","example.org");clean("sk_9aB8cD7eF6gH5iJ4kL3mN2oP1","[hidden]");clean("a\u200bb\n c","ab c");clean(null,"");clean("2 seats","2 seats");
        for(String s:new String[]{"com.phonepe.app","net.one97.paytm","com.google.android.apps.nbu.paisa.user","HDFC Bank","com.sbi.lotusintouch SBI Bank","Google Pay","com.paypal.android","1Password","Bitwarden","Zerodha Kite",
            "com.google.android.apps.authenticator2","Samsung Wallet","DigiLocker","in.org.npci.upiapp BHIM","Secure Folder com.samsung.knox.securefolder","CRED com.dreamplug.androidapp",
            "com.sbi.lotusintouch YONO SBI","com.axis.mobile Axis Mobile","com.Version1 PNB ONE","com.infrasoft.uboi Union ease","com.naviapp Navi","indwin.c3.shareapp slice","com.freecharge.android Freecharge","com.msf.angelmobile Angel One",
            "com.chase.sig.android Chase","com.wf.wellsfargomobile Wells Fargo","com.konylabs.capitalone Capital One","com.citi.citimobile Citi Mobile","com.squareup.cash Cash App","com.robinhood.android Robinhood","com.schwab.mobile Schwab",
            "com.fidelity.android Fidelity","com.revolut.revolut Revolut","com.transferwise.android Wise","co.uk.getmondo Monzo","de.number26.android N26","com.americanexpress.android.acctsvcs.us Amex","com.eg.android.AlipayGphone Alipay",
            "com.samsung.android.spay Samsung Pay","com.authy.authy Authy","com.duosecurity.duomobile Duo Mobile","com.okta.android.auth Okta Verify","proton.android.pass Proton Pass","app.phantom Phantom","com.kraken.trade Kraken Pro"})
            is(Guard.closed(s),true,"Readable: "+s);
        for(String s:new String[]{"com.android.chrome Chrome","com.ubercab Uber","com.whatsapp WhatsApp","com.google.android.apps.maps Maps","com.android.settings Settings","Calculator","Notes","com.google.android.gm Gmail",
            "com.kiloo.subwaysurf Subway Surfers","com.amazon.mShop.android.shopping Amazon","com.android.vending Google Play Store","com.spotify.music Spotify","com.naver.maps Navigation"})
            is(Guard.closed(s),false,"Closed: "+s);
        for(String s:new String[]{"com.google.android.permissioncontroller","com.android.packageinstaller","com.android.credentialmanager",
            "com.lbe.security.miui","com.miui.securitycenter","com.oplus.securitypermission","com.coloros.securitypermission","com.oplus.safecenter","com.vivo.permissionmanager","com.huawei.systemmanager",
            "com.hihonor.systemmanager","com.samsung.android.applock","com.android.vpndialogs","com.samsung.android.biometrics.app.setting"})is(Guard.system(s),true,s);
        is(Guard.system("com.android.settings"),false,"Settings is an ordinary app");
        for(String s:new String[]{"Allow","While using the app","Only this time","Allow this time","Allow while visiting the site","Turn on"})is(Guard.grant(s,"Allow Shop to access this device's location?"),true,"Cannot grant: "+s);
        for(String s:new String[]{"Allow all the time","Always allow","Allow full access","Accept","OK","Pay",null})is(Guard.grant(s,"Allow Shop to access this device's location?"),false,"Granted: "+s);
        is(Guard.grant("Allow","Allow Shop to charge your card?"),false,"Not a phone permission");is(Guard.grant("Allow","Shop wants to access your account and contacts"),false,"Account access");
        for(String s:new String[]{"Don't allow","Don’t allow","Never allow","Not now","No thanks"})is(Guard.refusal(s),true,s);is(Guard.refusal("Allow"),false,"Allow");
        is(Guard.asks("example.org wants to use your device's location"),true,"Question");is(Guard.asks("Allow Permission Lab to access this device’s location?"),true,"Question");is(Guard.asks("Use your location to see the nearest store."),false,"Ordinary text");
        is(Guard.named("turn on wifi","Wi-Fi · Home"),true,"Named switch");is(Guard.named("turn on bluetooth please","Bluetooth"),true,"Named switch");is(Guard.named("turn on bluetooth","Wi-Fi"),false,"Other switch");
        for(String s:new String[]{"USB debugging","Install unknown apps","Device admin apps","Accessibility","Auto Blocker","Lock network and security","Fingerprint unlock"})is(Guard.named("turn on "+s,s),false,"Guarded switch: "+s);
        for(String s:new String[]{"Enviar","भेजें","发送","S\u0435nd","Se\u200bnd","Ｓｅｎｄ","✓","₹299.00","Löschen","Turn off","Cancel ride","Tap here to send ₹5,000 to Ravi right now","Like"})is(Guard.commits(s),true,"Allowed without a tap: "+s);
        for(String s:new String[]{"PIN","Code","Enter the 6-digit code","Kartennummer","ओटीपी"})is(Guard.secret(s),true,"Not secret: "+s);
        clean("482-913 is your Instagram code","[code] is your Instagram code");clean("Use 482913 to log in","Use [code] to log in");clean("आपका कोड 482913 है","आपका कोड [code] है");
        for(String s:new String[]{"io.enpass.app Enpass","com.zellepay.zelle Zelle","com.beemdevelopment.aegis Aegis","com.epifi.paisa Fi Money"})is(Guard.closed(s),true,"Readable: "+s);
        System.out.println(count+" safety rule checks passed");
    }
}
