package com.chadrack.tchadlychat;
import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
public class GroupeMembresActivity extends Activity{
private String gid,moi,admin="";
private FirebaseFirestore db;
private LinearLayout liste;
private ListenerRegistration reg;
private final Map<String,String> pseudos=new HashMap<>();
private List<String> membres=new ArrayList<>();
@Override
protected void onCreate(Bundle b){
super.onCreate(b);
gid=getIntent().getStringExtra("gid");
FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
if(u==null||gid==null){finish();return;}
moi=u.getUid();
db=FirebaseFirestore.getInstance();
Theme.appliquerFond(this);
LinearLayout col=new LinearLayout(this);
col.setOrientation(LinearLayout.VERTICAL);
col.setBackgroundColor(Color.rgb(10,14,28));
LinearLayout entete=new LinearLayout(this);
entete.setOrientation(LinearLayout.HORIZONTAL);
entete.setGravity(Gravity.CENTER_VERTICAL);
entete.setPadding(dp(14),dp(12),dp(14),dp(12));
entete.setBackgroundColor(Color.rgb(90,0,230));
TextView retour=texte("⬅",22,true,Color.WHITE);
retour.setPadding(dp(8),0,dp(14),0);
retour.setOnClickListener(v->finish());
entete.addView(retour);
entete.addView(texte("Membres du groupe",18,true,Color.WHITE),new LinearLayout.LayoutParams(0,-2,1f));
col.addView(entete);
ScrollView sv=new ScrollView(this);
liste=new LinearLayout(this);
liste.setOrientation(LinearLayout.VERTICAL);
liste.setPadding(dp(14),dp(12),dp(14),dp(40));
sv.addView(liste);
col.addView(sv,new LinearLayout.LayoutParams(-1,0,1f));
setContentView(col);
}
@Override
protected void onStart(){
super.onStart();
reg=db.collection("groups").document(gid).addSnapshotListener((d,e)->{
if(e!=null||d==null||!d.exists())return;
admin=d.getString("admin")==null?"":d.getString("admin");
membres=new ArrayList<>();
Object m=d.get("membres");
if(m instanceof List)for(Object o:(List<?>)m)membres.add(String.valueOf(o));
afficher();
});
}
@Override
protected void onStop(){
if(reg!=null){reg.remove();reg=null;}
super.onStop();
}
private void afficher(){
liste.removeAllViews();
boolean estAdmin=moi.equals(admin);
if(estAdmin){
Button add=bouton("+ Ajouter un ami",Color.rgb(46,180,95));
add.setOnClickListener(v->choisirAmi());
LinearLayout.LayoutParams lpa=new LinearLayout.LayoutParams(-1,dp(48));
lpa.setMargins(0,0,0,dp(12));
liste.addView(add,lpa);
}
for(final String uid:membres){
chargerPseudo(uid);
liste.addView(ligne(uid,estAdmin));
}
}
private LinearLayout ligne(final String uid,boolean estAdmin){
LinearLayout row=new LinearLayout(this);
row.setOrientation(LinearLayout.VERTICAL);
row.setPadding(dp(12),dp(10),dp(12),dp(10));
row.setBackground(fond(Color.rgb(20,26,44),14));
LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
lp.setMargins(0,0,0,dp(8));
row.setLayoutParams(lp);
String nom=pseudos.containsKey(uid)?pseudos.get(uid):"…";
String role=uid.equals(admin)?"  · admin":"";
if(uid.equals(moi))nom=nom+" (toi)";
row.addView(texte(nom+role,16,true,Color.WHITE));
if(estAdmin&&!uid.equals(moi)){
LinearLayout actions=new LinearLayout(this);
actions.setOrientation(LinearLayout.HORIZONTAL);
actions.setPadding(0,dp(8),0,0);
Button nommer=bouton("Nommer admin",Color.rgb(70,110,170));
nommer.setOnClickListener(v->confirmer("Nommer cette personne admin ? Tu ne seras plus admin.",()->
Groupes.transfererAdmin(gid,moi,uid,retour("Admin transféré."))));
actions.addView(nommer,new LinearLayout.LayoutParams(0,dp(40),1f));
Button retirer=bouton("Retirer",Color.rgb(190,45,55));
LinearLayout.LayoutParams pr=new LinearLayout.LayoutParams(0,dp(40),1f);
pr.setMargins(dp(8),0,0,0);
retirer.setOnClickListener(v->confirmer("Retirer cette personne du groupe ?",()->
Groupes.retirerMembre(gid,moi,uid,retour("Membre retiré."))));
actions.addView(retirer,pr);
row.addView(actions);
}
return row;
}
private void chargerPseudo(final String uid){
if(pseudos.containsKey(uid))return;
pseudos.put(uid,"…");
db.collection("users").document(uid).get().addOnSuccessListener(us->{
String p=us.getString("pseudo");
pseudos.put(uid,p==null||p.trim().isEmpty()?"Utilisateur":p);
afficher();
});
}
private void choisirAmi(){
db.collection("friend_requests").whereEqualTo("from",moi).whereEqualTo("status","accepted").get()
.addOnSuccessListener(s->{
List<String> ids=new ArrayList<>();
for(DocumentSnapshot d:s.getDocuments()){
String t=d.getString("to");
if(t!=null&&!membres.contains(t))ids.add(t);
}
db.collection("friend_requests").whereEqualTo("to",moi).whereEqualTo("status","accepted").get()
.addOnSuccessListener(s2->{
for(DocumentSnapshot d:s2.getDocuments()){
String f=d.getString("from");
if(f!=null&&!membres.contains(f)&&!ids.contains(f))ids.add(f);
}
if(ids.isEmpty()){toast("Tous tes amis sont déjà dans le groupe.");return;}
afficherChoixAmis(ids);
});
});
}
private void afficherChoixAmis(final List<String> ids){
final String[] noms=new String[ids.size()];
for(int i=0;i<ids.size();i++){
final int idx=i;
db.collection("users").document(ids.get(i)).get().addOnSuccessListener(us->{
String p=us.getString("pseudo");
noms[idx]=p==null||p.trim().isEmpty()?"Utilisateur":p;
});
}
new AlertDialog.Builder(this)
.setTitle("Ajouter au groupe")
.setItems(nomsProvisoires(ids),(d,w)->Groupes.ajouterMembre(gid,moi,ids.get(w),retour("Membre ajouté.")))
.setNegativeButton("Annuler",null)
.show();
}
private String[] nomsProvisoires(List<String> ids){
String[] r=new String[ids.size()];
for(int i=0;i<ids.size();i++){
String p=pseudos.get(ids.get(i));
r[i]=p==null||p.equals("…")?"Ami":p;
}
return r;
}
private Groupes.Retour retour(final String ok){
return new Groupes.Retour(){
@Override public void ok(){toast(ok);}
@Override public void erreur(String m){toast(m);}
};
}
private void confirmer(String msg,final Runnable action){
new AlertDialog.Builder(this)
.setMessage(msg)
.setPositiveButton("Oui",(d,w)->action.run())
.setNegativeButton("Annuler",null)
.show();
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
b.setBackground(fond(couleur,12));
return b;
}
private GradientDrawable fond(int c,int rayon){
GradientDrawable g=new GradientDrawable();
g.setCornerRadius(dp(rayon));
g.setColor(c);
return g;
}
private void toast(String m){Toast.makeText(this,m,Toast.LENGTH_SHORT).show();}
private int dp(int v){return(int)(v*getResources().getDisplayMetrics().density+0.5f);}
}
