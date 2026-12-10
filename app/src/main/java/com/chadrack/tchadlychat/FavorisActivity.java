package com.chadrack.tchadlychat;
import android.app.Activity;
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
v.setText("Aucun favori. Appuie longuement sur un message puis choisis « ⭐ Favori ». Appuie sur un favori pour le retirer.");
v.setTextColor(Color.rgb(150,165,185));
col.addView(v);
return;
}
for(int i=0;i<n;i++){
try{
JSONObject o=Favoris.lire(this).getJSONObject(i);
final String id=o.optString("id");
TextView t=new TextView(this);
t.setText(o.optString("texte"));
t.setTextColor(Theme.texte(this));
t.setTextSize(15*Theme.facteur(this));
t.setPadding(dp(12),dp(12),dp(12),dp(12));
t.setBackgroundColor(Color.rgb(22,28,42));
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
p.setMargins(0,dp(8),0,0);
col.addView(t,p);
t.setOnClickListener(v->{
Favoris.basculer(this,id,"");
Toast.makeText(this,"Favori retiré.",Toast.LENGTH_SHORT).show();
afficher();
});
}catch(Exception ignored){}
}
}
private int dp(int v){return(int)(v*getResources().getDisplayMetrics().density+0.5f);}
}
