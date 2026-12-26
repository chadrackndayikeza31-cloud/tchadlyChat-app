package com.chadrack.tchadlychat;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
public class GroupeChatActivity extends Activity{
private String gid,moi,admin="",ecrire="tous";
private FirebaseFirestore db;
private TextView titre,btnMenu;
private LinearLayout messagesView;
private ScrollView sv;
private EditText etMsg;
private Button btnEnvoyer;
private ListenerRegistration regGroupe,regMessages;
private List<DocumentSnapshot> dernier=new ArrayList<>();
private final Map<String,String> pseudos=new HashMap<>();
@Override
protected void onCreate(Bundle b){
super.onCreate(b);
gid=getIntent().getStringExtra("gid");
FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
if(u==null||gid==null){finish();return;}
moi=u.getUid();
db=FirebaseFirestore.getInstance();
Theme.appliquerFond(this);
LinearLayout root=new LinearLayout(this);
root.setOrientation(LinearLayout.VERTICAL);
LinearLayout barre=new LinearLayout(this);
barre.setOrientation(LinearLayout.HORIZONTAL);
barre.setGravity(Gravity.CENTER_VERTICAL);
barre.setPadding(dp(8),dp(12),dp(8),dp(12));
barre.setBackgroundColor(Color.rgb(90,0,230));
TextView retour=texte("⬅",22,true,Color.WHITE);
retour.setPadding(dp(8),0,dp(14),0);
retour.setOnClickListener(v->finish());
barre.addView(retour);
titre=texte("Groupe",18,true,Color.WHITE);
barre.addView(titre,new LinearLayout.LayoutParams(0,-2,1f));
btnMenu=texte("⋮",22,true,Color.WHITE);
btnMenu.setPadding(dp(12),0,dp(12),0);
btnMenu.setOnClickListener(v->ouvrirMenu());
barre.addView(btnMenu);
root.addView(barre,new LinearLayout.LayoutParams(-1,-2));
sv=new ScrollView(this);
messagesView=new LinearLayout(this);
messagesView.setOrientation(LinearLayout.VERTICAL);
messagesView.setPadding(dp(12),dp(8),dp(12),dp(8));
sv.addView(messagesView);
root.addView(sv,new LinearLayout.LayoutParams(-1,0,1f));
LinearLayout bas=new LinearLayout(this);
bas.setOrientation(LinearLayout.HORIZONTAL);
bas.setGravity(Gravity.CENTER_VERTICAL);
bas.setPadding(dp(8),dp(8),dp(8),dp(8));
etMsg=new EditText(this);
etMsg.setHint("Écrire un message");
etMsg.setHintTextColor(Color.rgb(120,135,160));
etMsg.setTextColor(Color.WHITE);
etMsg.setBackground(fond(Color.rgb(30,36,60),22));
etMsg.setPadding(dp(14),0,dp(14),0);
bas.addView(etMsg,new LinearLayout.LayoutParams(0,dp(46),1f));
btnEnvoyer=bouton("Envoyer",Color.rgb(46,120,220));
btnEnvoyer.setOnClickListener(v->envoyer());
LinearLayout.LayoutParams pe=new LinearLayout.LayoutParams(dp(96),dp(46));
pe.setMargins(dp(8),0,0,0);
bas.addView(btnEnvoyer,pe);
root.addView(bas,new LinearLayout.LayoutParams(-1,-2));
setContentView(root);
}
@Override
protected void onStart(){
super.onStart();
regGroupe=db.collection("groups").document(gid).addSnapshotListener((d,e)->{
if(e!=null){toast("Accès au groupe impossible.");finish();return;}
if(d==null||!d.exists()){toast("Ce groupe n'existe plus.");finish();return;}
String nom=d.getString("nom");
titre.setText(nom==null?"Groupe":nom);
admin=d.getString("admin")==null?"":d.getString("admin");
ecrire=d.getString("ecrire")==null?"tous":d.getString("ecrire");
majSaisie();
});
regMessages=db.collection("group_messages").document(gid).collection("messages")
.orderBy("timestamp",Query.Direction.ASCENDING)
.addSnapshotListener((s,e)->{
if(e!=null||s==null)return;
dernier=new ArrayList<>(s.getDocuments());
afficherMessages(dernier);
});
}
@Override
protected void onStop(){
if(regGroupe!=null){regGroupe.remove();regGroupe=null;}
if(regMessages!=null){regMessages.remove();regMessages=null;}
super.onStop();
}
private boolean peutEcrire(){
return "tous".equals(ecrire)||moi.equals(admin);
}
private void majSaisie(){
boolean ok=peutEcrire();
etMsg.setEnabled(ok);
etMsg.setHint(ok?"Écrire un message":"Seul l'admin peut écrire ici");
btnEnvoyer.setEnabled(ok);
}
private void afficherMessages(List<DocumentSnapshot> docs){
messagesView.removeAllViews();
for(DocumentSnapshot d:docs){
String sender=d.getString("sender");
String text=d.getString("text");
boolean mien=moi.equals(sender);
TextView t=new TextView(this);
String corps=text==null?"":text;
t.setText(mien?corps:(nomDe(sender)+"\n"+corps));
t.setTextColor(Color.WHITE);
t.setTextSize(15);
t.setPadding(dp(12),dp(8),dp(12),dp(8));
t.setBackground(fond(mien?Color.rgb(100,40,230):Color.rgb(40,44,56),14));
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);
p.gravity=mien?Gravity.END:Gravity.START;
p.setMargins(0,dp(6),0,dp(2));
messagesView.addView(t,p);
}
sv.post(()->sv.fullScroll(View.FOCUS_DOWN));
}
private String nomDe(final String uid){
if(uid==null)return "?";
if(pseudos.containsKey(uid))return pseudos.get(uid);
pseudos.put(uid,"…");
db.collection("users").document(uid).get().addOnSuccessListener(us->{
String p=us.getString("pseudo");
pseudos.put(uid,p==null||p.trim().isEmpty()?"Utilisateur":p);
afficherMessages(dernier);
});
return "…";
}
private void envoyer(){
String t=etMsg.getText().toString().trim();
if(t.isEmpty())return;
if(!peutEcrire()){toast("Seul l'admin peut écrire ici.");return;}
Map<String,Object> m=new HashMap<>();
m.put("sender",moi);
m.put("text",t);
m.put("timestamp",Timestamp.now());
db.collection("group_messages").document(gid).collection("messages").add(m)
.addOnSuccessListener(r->etMsg.setText(""))
.addOnFailureListener(e->toast("Envoi impossible."));
}
private void ouvrirMenu(){
PopupMenu pm=new PopupMenu(this,btnMenu);
pm.getMenu().add(0,3,0,"👥 Membres");
if(moi.equals(admin))pm.getMenu().add(0,4,0,"✏ Renommer le groupe");
pm.getMenu().add(0,1,0,"🚪 Quitter le groupe");
if(moi.equals(admin))pm.getMenu().add(0,2,1,"🗑 Supprimer le groupe");
pm.setOnMenuItemClickListener(it->{
if(it.getItemId()==4){renommerGroupe();}else if(it.getItemId()==3){Intent mi=new Intent(this,GroupeMembresActivity.class);mi.putExtra("gid",gid);startActivity(mi);}else if(it.getItemId()==1){
confirmer("Quitter ce groupe ?",()->Groupes.quitter(gid,moi,retour()));
}else{
confirmer("Supprimer le groupe pour tout le monde ?",()->Groupes.supprimer(gid,moi,retour()));
}
return true;
});
pm.show();
}
private Groupes.Retour retour(){
return new Groupes.Retour(){
@Override public void ok(){toast("Fait.");finish();}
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
b.setBackground(fond(couleur,14));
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
private void renommerGroupe(){
final EditText et=new EditText(this);
et.setText(titre.getText().toString());
et.setSingleLine(true);
et.setSelection(et.getText().length());
new AlertDialog.Builder(this)
.setTitle("Nouveau nom du groupe")
.setView(et)
.setPositiveButton("Enregistrer",(d,w)->Groupes.renommer(gid,moi,et.getText().toString(),new Groupes.Retour(){
@Override public void ok(){toast("Nom mis à jour.");}
@Override public void erreur(String m){toast(m);}
}))
.setNegativeButton("Annuler",null)
.show();
}
}
