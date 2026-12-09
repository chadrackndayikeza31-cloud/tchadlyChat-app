package com.chadrack.tchadlychat;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;
public class SharePost{
public static final String BASE="https://tchadlychat-server.onrender.com/post/";
public static void afficher(final Activity a,final String postId,final String titre){
final String lien=BASE+postId;
String[] options={"Discussion","Copier le lien","Plus"};
new AlertDialog.Builder(a).setTitle("Partager la publication").setItems(options,(d,w)->{
if(w==0){
Intent i=new Intent(a,DiscussionsActivity.class);
i.putExtra("mode","partage");
i.putExtra("texte",lien);
a.startActivity(i);
}else if(w==1){
ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
if(cm!=null)cm.setPrimaryClip(ClipData.newPlainText("lien",lien));
Toast.makeText(a,"Lien copié.",Toast.LENGTH_SHORT).show();
}else{
Intent s=new Intent(Intent.ACTION_SEND);
s.setType("text/plain");
s.putExtra(Intent.EXTRA_TEXT,(titre==null?"":titre+"\n")+lien);
a.startActivity(Intent.createChooser(s,"Partager via"));
}
}).show();
}
}
