package com.chadrack.tchadlychat;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
public class FavorisActivity extends Activity{
private LinearLayout col;
@Override
protected void onCreate(Bundle b){
super.onCreate(b);
ScrollView sv=new ScrollView(this);
col=new LinearLayout(this);
col.setOrientation(LinearLayout.VERTICAL);
col.setPadding(dp(16),dp(20),dp(16),dp(20));
sv.addView(col);
setContentView(sv);
Theme.appliquerFond(this);
afficher();
}
@Override
protected void onResume(){
super.onResume();
afficher();
}
private void afficher(){
col.removeAllViews();
TextView titre=new TextView(this);
titre.setText("⭐ Messages favoris");
titre.setTextColor(Theme.texte(this));
titre.setTextSize(20);
col.addView(titre);
int n=Favoris.lire(this).length();
if(n==0){
TextView v=new TextView(this);
v.setText("Aucun favori. Appuie longuement sur un message puis choisis « ⭐ Favori ». Appui court : ouvrir la conversation. Appui long : copier ou supprimer.");
v.setTextColor(Color.rgb(150,165,185));
col.addView(v);
return;
}
for(int i=0;i<n;i++){
try{
final JSONObject o=Favoris.lire(this).getJSONObject(i);
final String id=o.optString("id");
final String texte=o.optString("texte");
final String partenaire=o.optString("partenaire");
TextView t=new TextView(this);
t.setText(texte);
t.setTextColor(Theme.texte(this));
t.setTextSize(15*Theme.facteur(this));
t.setPadding(dp(12),dp(12),dp(12),dp(12));
t.setBackgroundColor(Color.rgb(22,28,42));
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
p.setMargins(0,dp(8),0,0);
col.addView(t,p);
t.setOnClickListener(v->{
if(partenaire.isEmpty()){toast("Conversation introuvable.");return;}
Intent it=new Intent(this,ChatActivity.class);
it.putExtra("receiverUid",partenaire);
it.putExtra("messageFavori",id);
startActivity(it);
});
t.setOnLongClickListener(v->{
new AlertDialog.Builder(this)
.setItems(new String[]{"Copier","Supprimer des favoris"},(d,w)->{
if(w==0){
ClipboardManager cm=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
if(cm!=null){cm.setPrimaryClip(ClipData.newPlainText("favori",texte));toast("Copié.");}
}else{
Favoris.retirer(this,id);
toast("Retiré des favoris.");
afficher();
}
}).show();
return true;
});
}catch(Exception ignored){}
}
}
private void toast(String m){Toast.makeText(this,m,Toast.LENGTH_SHORT).show();}
private int dp(int v){return(int)(v*getResources().getDisplayMetrics().density+0.5f);}
}
