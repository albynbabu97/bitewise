package site.albyn.bitewise

import android.content.pm.PackageInfo
import android.content.pm.Signature
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class UpdateTest {
    private fun pkg(code:Int, sign:Int=1, id:String="site.albyn.bitewise")=PackageInfo().apply{
        packageName=id
        versionCode=code
        signatures=arrayOf(Signature(byteArrayOf(sign.toByte())))
    }
    @Test fun onlyExpectedSignedUpgrade(){
        val installed=pkg(13)
        PhoneActivity.verifyArchive(installed,pkg(14),14)
        for(apk in listOf(pkg(14,2),pkg(14,1,"other"),pkg(15),null)){
            assertThrows(SecurityException::class.java){PhoneActivity.verifyArchive(installed,apk,14)}
        }
        assertThrows(SecurityException::class.java){PhoneActivity.verifyArchive(installed,pkg(12),12)}
    }
    @Test fun readOnlyHandoff(){
        val uri=android.net.Uri.parse("content://site.albyn.bitewise.cards/updates/Bitewise-456.apk")
        val intent=PhoneActivity.openVerifiedApk(uri)
        assertEquals(android.content.Intent.ACTION_VIEW,intent.action)
        assertEquals(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,intent.flags)
        assertEquals("application/vnd.android.package-archive",intent.type)
        assertEquals(uri,intent.data)
        for(bad in listOf("file:///tmp/app.apk","content://other/updates/test.apk","content://site.albyn.bitewise.cards/cards/test.apk")){
            assertThrows(IllegalArgumentException::class.java){PhoneActivity.openVerifiedApk(android.net.Uri.parse(bad))}
        }
    }
    @Test fun transferChecks(){
        val bytes=ByteArray(72000){it.toByte()}
        val digest="sha256:"+MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
        val size=bytes.size.toLong()
        fun copy(expected:Long,sha:String):ByteArray{
            val out=ByteArrayOutputStream()
            PhoneActivity.copyVerified(bytes.inputStream(),out,expected,sha)
            return out.toByteArray()
        }
        assertArrayEquals(bytes,copy(size,digest))
        assertEquals(size,PhoneActivity.received)
        assertThrows(SecurityException::class.java){copy(size-1,digest)}
        assertThrows(SecurityException::class.java){copy(size+1,digest)}
        assertThrows(SecurityException::class.java){copy(size,"sha256:"+"0".repeat(64))}
    }
}
