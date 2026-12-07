package com.chadrack.tchadlychat;import android.app.Activity;import android.app.AlertDialog;import android.content.Intent;import android.widget.Toast;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.TimeUnit;
public class SuppressionCompte{
private static final String SERVEUR="https://tchadlychat-server.onrender.com/delete-account";public static void confirmer(final Activity a){
new AlertDialog.Builder(a)
.setTitle("Supprimer le compte")
.setMessage("Ton profil, ton pseudo et ton accès seront supprimés. Cette action est définitive.")
.setPositiveButton("Supprimer",(d,w)->supprimer(a))
.setNegativeButton("Annuler",null)
.show();
}
private static void supprimer(final Activity a){
Toast.makeText(a,"Suppression en cours...",Toast.LENGTH_SHORT).show();
new Thread(()->{
try{
FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
if(u==null){finir(a,"Aucun compte connecté.");return;}
String token=Tasks.await(u.getIdToken(false),20,TimeUnit.SECONDS).getToken();HttpURLConnection c=(HttpURLConnection)new URL(SERVEUR).openConnection();
c.setRequestMethod("POST");
c.setConnectTimeout(30000);
c.setReadTimeout(60000);
c.setDoOutput(true);
c.setRequestProperty("Content-Type","application/json; charset=UTF-8");
c.setRequestProperty("Authorization","Bearer "+token);
byte[] corps="{}".getBytes("UTF-8");
c.setFixedLengthStreamingMode(corps.length);
try(OutputStream o=c.getOutputStream()){o.write(corps);}
int code=c.getResponseCode();
c.disconnect();if(code<200||code>=300){finir(a,"Suppression impossible ("+code+").");return;}
FirebaseAuth.getInstance().signOut();
a.runOnUiThread(()->{
Intent i=new Intent(a,MainActivity.class);
i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
a.startActivity(i);
a.finish();
});
}catch(Exception e){
finir(a,"Suppression impossible: "+e.getMessage());
}
}).start();
}private static void finir(final Activity a,final String msg){
a.runOnUiThread(()->Toast.makeText(a,msg,Toast.LENGTH_LONG).show());
}
}
