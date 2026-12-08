package com.chadrack.tchadlychat;import android.app.Activity;import android.content.Intent;import android.graphics.Color;import android.graphics.Typeface;import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import java.util.HashMap;
import java.util.Map;
public class ConfidentialiteActivity extends Activity{
private static final String[] CHAMPS={Confidentialite.VILLE,Confidentialite.NAISSANCE,Confidentialite.EN_LIGNE};
private static final String[] TITRES={"Ville","Date de naissance","Statut « en ligne »"};
private final Map<String,String> choix=new HashMap<>();
private final Map<String,Button> btnTous=new HashMap<>();
private final Map<String,Button> btnPersonne=new HashMap<>();
private String moi;@Override
protected void onCreate(Bundle b){
super.onCreate(b);
if(FirebaseAuth.getInstance().getCurrentUser()==null){finish();return;}
moi=FirebaseAuth.getInstance().getCurrentUser().getUid();
ScrollView sv=new ScrollView(this);
sv.setBackgroundColor(Color.rgb(12,16,26));
LinearLayout col=new LinearLayout(this);
col.setOrientation(LinearLayout.VERTICAL);
col.setPadding(dp(20),dp(24),dp(20),dp(24));
sv.addView(col);
TextView titre=new TextView(this);
titre.setText("Confidentialité");
titre.setTextColor(Color.WHITE);
titre.setTextSize(22);
titre.setTypeface(null,Typeface.BOLD);
col.addView(titre);
TextView info=new TextView(this);
info.setText("Choisis qui peut voir ces informations sur ton profil.");
info.setTextColor(Color.rgb(150,165,185));
info.setTextSize(13);
info.setPadding(0,dp(6),0,dp(12));
col.addView(info);for(int i=0;i<CHAMPS.length;i++){
final String champ=CHAMPS[i];
choix.put(champ,Confidentialite.TOUS);
TextView label=new TextView(this);
label.setText(TITRES[i]);
label.setTextColor(Color.WHITE);
label.setTextSize(15);
label.setPadding(0,dp(14),0,dp(6));
col.addView(label);
LinearLayout ligne=new LinearLayout(this);
ligne.setOrientation(LinearLayout.HORIZONTAL);
Button t=new Button(this);
t.setText("Tout le monde");
t.setAllCaps(false);
t.setTextColor(Color.WHITE);
t.setOnClickListener(v->changer(champ,Confidentialite.TOUS));
btnTous.put(champ,t);
ligne.addView(t,new LinearLayout.LayoutParams(0,dp(44),1f));Button p=new Button(this);
p.setText("Personne");
p.setAllCaps(false);
p.setTextColor(Color.WHITE);
p.setOnClickListener(v->changer(champ,Confidentialite.PERSONNE));
btnPersonne.put(champ,p);
LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),1f);
lp.setMargins(dp(8),0,0,0);
ligne.addView(p,lp);
col.addView(ligne);
}
setContentView(sv);
FirebaseFirestore.getInstance().collection("users").document(moi).get().addOnSuccessListener(d->{
for(String c:CHAMPS)choix.put(c,Confidentialite.valeur(d,c));
rafraichir();
});
rafraichir();
}private void changer(String champ,String valeur){
choix.put(champ,valeur);
rafraichir();
Map<String,Object> visi=new HashMap<>();
visi.putAll(choix);
Map<String,Object> data=new HashMap<>();
data.put("visibilite",visi);
FirebaseFirestore.getInstance().collection("users").document(moi).set(data,SetOptions.merge())
.addOnSuccessListener(v->Toast.makeText(this,"Enregistré",Toast.LENGTH_SHORT).show())
.addOnFailureListener(e->Toast.makeText(this,"Échec de l'enregistrement.",Toast.LENGTH_SHORT).show());
}
private void rafraichir(){
for(String c:CHAMPS){
boolean tous=Confidentialite.TOUS.equals(choix.get(c));
styler(btnTous.get(c),tous);
styler(btnPersonne.get(c),!tous);
}
}private void styler(Button b,boolean actif){
if(b==null)return;
b.setBackgroundColor(actif?Color.rgb(46,180,95):Color.rgb(55,70,95));
}
private int dp(int v){return(int)(v*getResources().getDisplayMetrics().density+0.5f);}
}
