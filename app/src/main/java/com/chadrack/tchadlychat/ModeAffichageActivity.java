package com.chadrack.tchadlychat;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
public class ModeAffichageActivity extends Activity{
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
titre.setText("Mode d'affichage");
titre.setTextColor(Color.WHITE);
titre.setTextSize(24);
titre.setTypeface(null,Typeface.BOLD);
root.addView(titre,lp(-1,-2,0,0,0,24));
Button bAuto=bouton("🌓 Automatique (suit le téléphone)",Color.rgb(70,110,170));
bAuto.setOnClickListener(v->{Theme.definirModeAuto(this,0);recreate();});
root.addView(bAuto,lp(-1,dp(50),0,0,0,8));
Button bSombre=bouton("🌙 Mode sombre",Color.rgb(70,110,170));
bSombre.setOnClickListener(v->{Theme.definirModeAuto(this,1);recreate();});
root.addView(bSombre,lp(-1,dp(50),0,0,0,8));
Button bClair=bouton("☀ Mode clair",Color.rgb(70,110,170));
bClair.setOnClickListener(v->{Theme.definirModeAuto(this,2);recreate();});
root.addView(bClair,lp(-1,dp(50),0,0,0,12));
Button bPetit=bouton("A petit",Color.rgb(70,110,170));
bPetit.setOnClickListener(v->{Theme.definirTaille(this,0);recreate();});
root.addView(bPetit,lp(-1,dp(50),0,0,0,8));
Button bNormal=bouton("A normal",Color.rgb(70,110,170));
bNormal.setOnClickListener(v->{Theme.definirTaille(this,1);recreate();});
root.addView(bNormal,lp(-1,dp(50),0,0,0,8));
Button bGrand=bouton("A grand",Color.rgb(70,110,170));
bGrand.setOnClickListener(v->{Theme.definirTaille(this,2);recreate();});
root.addView(bGrand,lp(-1,dp(50),0,0,0,20));
Button bSauver=bouton("Sauvegarder",Color.rgb(46,180,95));
bSauver.setOnClickListener(v->{Toast.makeText(this,"Enregistré.",Toast.LENGTH_SHORT).show();finish();});
root.addView(bSauver,lp(-1,dp(50),0,0,0,12));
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
}
