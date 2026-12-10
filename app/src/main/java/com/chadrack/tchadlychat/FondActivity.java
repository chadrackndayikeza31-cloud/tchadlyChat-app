package com.chadrack.tchadlychat;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
public class FondActivity extends Activity{
private static final int REQ_PHOTO=4101;
private int couleurChoisie;
private String imageChoisie;
private final int[] couleurs={Color.rgb(12,16,26),Color.rgb(60,20,110),Color.rgb(10,50,35),Color.rgb(45,45,50),Color.rgb(245,247,250),Color.rgb(80,20,25)};
private final String[] noms={"Bleu nuit","Violet","Vert foncé","Gris","Blanc","Rouge foncé"};
@Override
protected void onCreate(Bundle b){
super.onCreate(b);
couleurChoisie=Theme.fondCouleur(this);
imageChoisie=Theme.fondImage(this);
ScrollView sv=new ScrollView(this);
sv.setBackgroundColor(Color.rgb(12,16,26));
LinearLayout col=new LinearLayout(this);
col.setOrientation(LinearLayout.VERTICAL);
col.setPadding(dp(20),dp(24),dp(20),dp(24));
sv.addView(col);
TextView titre=new TextView(this);
titre.setText("Fond de l'application");
titre.setTextColor(Color.WHITE);
titre.setTextSize(22);
titre.setTypeface(null,Typeface.BOLD);
col.addView(titre);
TextView info=new TextView(this);
info.setText("Choisis une couleur ou une photo de ton téléphone. Tu vois l'aperçu avant de sauvegarder.");
info.setTextColor(Color.rgb(150,165,185));
info.setTextSize(13);
info.setPadding(0,dp(6),0,dp(12));
col.addView(info);
for(int i=0;i<couleurs.length;i++){
final int c=couleurs[i];
Button bc=new Button(this);
bc.setText(noms[i]);
bc.setAllCaps(false);
bc.setTextColor(c==couleurs[4]?Color.BLACK:Color.WHITE);
bc.setBackgroundColor(c);
bc.setOnClickListener(v->{couleurChoisie=c;imageChoisie=null;apercu();});
col.addView(bc,lp(-1,48,0,0,0,8));
}
Button photo=bouton("Choisir la photo",Color.rgb(70,110,170));
photo.setOnClickListener(v->choisirPhoto());
col.addView(photo,lp(-1,48,0,8,0,16));
Button sauv=bouton("Sauvegarder",Color.rgb(46,180,95));
sauv.setOnClickListener(v->{
Theme.sauvegarderFond(this,couleurChoisie,imageChoisie);
Toast.makeText(this,"Fond enregistré.",Toast.LENGTH_SHORT).show();
finish();
});
col.addView(sauv,lp(-1,50,0,0,0,12));
Button retour=bouton("Retour",Color.rgb(90,90,90));
retour.setOnClickListener(v->{annulerApercu();finish();});
col.addView(retour,lp(-1,50,0,0,0,0));
setContentView(sv);
}
private Button bouton(String t,int c){
Button b=new Button(this);
b.setText(t);
b.setAllCaps(false);
b.setTextColor(Color.WHITE);
b.setBackgroundColor(c);
return b;
}
private LinearLayout.LayoutParams lp(int w,int h,int ml,int mt,int mr,int mb){
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,dp(h));
p.setMargins(dp(ml),dp(mt),dp(mr),dp(mb));
return p;
}
private void choisirPhoto(){
Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
i.addCategory(Intent.CATEGORY_OPENABLE);
i.setType("image/*");
startActivityForResult(i,REQ_PHOTO);
}
@Override
protected void onActivityResult(int req,int res,Intent data){
super.onActivityResult(req,res,data);
if(req!=REQ_PHOTO||res!=RESULT_OK||data==null||data.getData()==null)return;
String p=copierImage(data.getData());
if(p==null){Toast.makeText(this,"Image impossible à charger.",Toast.LENGTH_SHORT).show();return;}
imageChoisie=p;
couleurChoisie=0;
apercu();
}
private String copierImage(Uri uri){
try{
File f=new File(getFilesDir(),"fond_"+System.currentTimeMillis()+".jpg");
try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(f)){
if(in==null)return null;
byte[] buf=new byte[8192];
int n;
while((n=in.read(buf))!=-1)out.write(buf,0,n);
}
return f.getAbsolutePath();
}catch(Exception e){
return null;
}
}
private void apercu(){Theme.appliquerApercu(this,couleurChoisie,imageChoisie);}
private void annulerApercu(){Theme.appliquerFond(this);}
@Override
public void onBackPressed(){annulerApercu();super.onBackPressed();}
private int dp(int v){return(int)(v*getResources().getDisplayMetrics().density+0.5f);}
}
