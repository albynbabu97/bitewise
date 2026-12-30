package site.albyn.bitewise;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

public class Result extends Activity {
    protected void onCreate(android.os.Bundle state){
        super.onCreate(state);
        int status=getIntent().getIntExtra(PackageInstaller.EXTRA_STATUS,1);
        if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
            Intent confirm=getIntent().getParcelableExtra(Intent.EXTRA_INTENT);
            Main.status="Review the Android installation prompt";
            if(confirm!=null)startActivity(confirm);
        }else {
            Main.status=status==0?"Updated":"Android cancelled or blocked installation";
            Toast.makeText(this,status==0?"Bitewise updated":"Update cancelled or failed",Toast.LENGTH_LONG).show();
        }
        finish();
    }
}
