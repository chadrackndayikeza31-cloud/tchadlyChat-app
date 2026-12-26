package com.chadrack.tchadlychat;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.List;
public class GroupesActivity extends Activity{
private String moi;
private FirebaseFirestore db;
private LinearLayout liste;
private ListenerRegistration reg;
@Override
protected void onCreate(Bundle b){
super.onCreate(b);
FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
if(u==null){finish();return;}
moi=u.getUid();
db=FirebaseFirestore.getInstance();
Theme.appliquerFond(this);
LinearLayout col=new LinearLayout(this);
col.setOrientation(LinearLayout.VERTICAL);
col.setBackgroundColor(Color.rgb(10,14,28));
LinearLayout entete=new LinearLayout(this);
entete.setOrientation(LinearLayout.HORIZONTAL);
entete.setGravity(Gravity.CENTER_VERTICAL);
entete.setPadding(dp(18),dp(14),dp(18),dp(14));
entete.setBackgroundColor(Color.rgb(90,0,230));
TextView titre=texte("Groupes",22,true,Color.WHITE);
entete.addView(titre,new LinearLayout.LayoutParams(0,-2,1f));
Button nouveau=bouton("+ Nouveau groupe",Color.rgb(46,180,95));
nouveau.setOnClickListener(v->startActivity(new Intent(this,GroupeActivity.class)));
entete.addView(nouveau,new LinearLayout.LayoutParams(-2,dp(40)));
col.addView(entete);
ScrollView sv=new ScrollView(this);
liste=new LinearLayout(this);
liste.setOrientation(LinearLayout.VERTICAL);
liste.setPadding(dp(14),dp(12),dp(14),dp(90));
sv.addView(liste);
col.addView(sv,new LinearLayout.LayoutParams(-1,0,1f));
setContentView(col);
BarreNav.ajouter(this,BarreNav.GROUPES);
}
@Override
protected void onStart(){
super.onStart();
reg=db.collection("groups").whereArrayContains("membres",moi).addSnapshotListener((s,e)->{
if(e!=null||s==null)return;
afficher(s.getDocuments());
});
}
@Override
protected void onStop(){
if(reg!=null){reg.remove();reg=null;}
super.onStop();
}
private void afficher(List<DocumentSnapshot> docs){
liste.removeAllViews();
if(docs.isEmpty()){
liste.addView(texte("Aucun groupe pour le moment. Appuie sur « + Nouveau groupe ».",14,false,Color.rgb(150,165,190)));
return;
}
for(DocumentSnapshot d:docs)liste.addView(ligne(d));
}
private LinearLayout ligne(final DocumentSnapshot d){
String nom=d.getString("nom");
int n=0;
Object m=d.get("membres");
if(m instanceof List)n=((List<?>)m).size();
LinearLayout row=new LinearLayout(this);
row.setOrientation(LinearLayout.VERTICAL);
row.setPadding(dp(14),dp(12),dp(14),dp(12));
row.setBackground(fond(Color.rgb(20,26,44),16));
LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
lp.setMargins(0,0,0,dp(10));
row.setLayoutParams(lp);
row.addView(texte(nom==null?"Groupe":nom,17,true,Color.WHITE));
row.addView(texte(n+" membre"+(n>1?"s":""),13,false,Color.rgb(150,165,190)));
row.setOnClickListener(v->{
Intent i=new Intent(this,GroupeChatActivity.class);
i.putExtra("gid",d.getId());
startActivity(i);
});
return row;
}
private TextView texte(String t,int size,boolean gras,int couleur){
TextView v=new TextView(this);
v.setText(t);
v.setTextSize(size);
v.setTextColor(couleur);
if(gras)v.setTypeface(null,Typeface.BOLD);
return v;
}
private Button bouton(String t,int couleur){
Button b=new Button(this);
b.setText(t);
b.setAllCaps(false);
b.setTextColor(Color.WHITE);
b.setBackground(fond(couleur,14));
return b;
}
private GradientDrawable fond(int c,int rayon){
GradientDrawable g=new GradientDrawable();
g.setCornerRadius(dp(rayon));
g.setColor(c);
return g;
}
private int dp(int v){return(int)(v*getResources().getDisplayMetrics().density+0.5f);}
}
