package com.chadrack.tchadlychat;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
public class ParametresActivity extends Activity{
@Override
protected void onCreate(Bundle savedInstanceState){
super.onCreate(savedInstanceState);
Theme.appliquerFond(this);
construireUi();
}
private void construireUi(){
ScrollView sv=new ScrollView(this);
sv.setBackgroundColor(Color.rgb(18,24,34));
LinearLayout root=new LinearLayout(this);
root.setOrientation(LinearLayout.VERTICAL);
root.setGravity(Gravity.CENTER_HORIZONTAL);
root.setPadding(dp(24),dp(24),dp(24),dp(24));
TextView titre=new TextView(this);
titre.setText("Paramètres");
titre.setTextColor(Color.WHITE);
titre.setTextSize(24);
titre.setTypeface(null,Typeface.BOLD);
root.addView(titre,lp(-1,-2,0,0,0,24));
Button bProfil=bouton("👤 Modifier mon profil",Color.rgb(70,110,170));
bProfil.setOnClickListener(v->startActivity(new Intent(this,ModifierProfilActivity.class)));
root.addView(bProfil,lp(-1,dp(50),0,0,0,12));
Button bAffichage=bouton("🎨 Mode d'affichage",Color.rgb(70,110,170));
bAffichage.setOnClickListener(v->startActivity(new Intent(this,ModeAffichageActivity.class)));
root.addView(bAffichage,lp(-1,dp(50),0,0,0,12));
Button bFond=bouton("🖼 Fond de l'application",Color.rgb(70,110,170));
bFond.setOnClickListener(v->startActivity(new Intent(this,FondActivity.class)));
root.addView(bFond,lp(-1,dp(50),0,0,0,12));
Button bFavoris=bouton("⭐ Messages favoris",Color.rgb(70,110,170));
bFavoris.setOnClickListener(v->startActivity(new Intent(this,FavorisActivity.class)));
root.addView(bFavoris,lp(-1,dp(50),0,0,0,12));
Button bAcc=bouton(accusesActifs()?"✔✔ Accusés de lecture : activés":"✔✔ Accusés de lecture : désactivés",Color.rgb(70,110,170));
bAcc.setOnClickListener(v->{boolean a=!accusesActifs();getSharedPreferences("tchadly_prefs",MODE_PRIVATE).edit().putBoolean("accuses",a).apply();recreate();});
root.addView(bAcc,lp(-1,dp(50),0,0,0,12));
Button bRetour=bouton("Retourner",Color.rgb(90,90,90));
bRetour.setOnClickListener(v->finish());
root.addView(bRetour,lp(-1,dp(50),0,0,0,0));
sv.addView(root);
setContentView(sv);
}
private Button bouton(String texte,int couleur){
Button b=new Button(this);
b.setText(texte);
b.setAllCaps(false);
b.setTextColor(Color.WHITE);
b.setBackgroundColor(couleur);
return b;
}
private LinearLayout.LayoutParams lp(int w,int h,int l,int t,int r,int b){
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h);
p.setMargins(dp(l),dp(t),dp(r),dp(b));
return p;
}
private int dp(int v){
return(int)(v*getResources().getDisplayMetrics().density+0.5f);
}
private boolean accusesActifs(){
return getSharedPreferences("tchadly_prefs",MODE_PRIVATE).getBoolean("accuses",true);
}
}
