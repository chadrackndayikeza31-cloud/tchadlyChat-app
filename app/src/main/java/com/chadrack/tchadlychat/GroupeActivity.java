package com.chadrack.tchadlychat;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
public class GroupeActivity extends Activity{
private String moi;
private FirebaseFirestore db;
private EditText etNom;
private String ecrire="tous";
private LinearLayout listeAmis;
private Button btnCreer;
private final Map<String,CheckBox> cases=new HashMap<>();
private final Set<String> vus=new HashSet<>();
@Override
protected void onCreate(Bundle b){
super.onCreate(b);
FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
if(u==null){finish();return;}
moi=u.getUid();
db=FirebaseFirestore.getInstance();
Theme.appliquerFond(this);
ScrollView sv=new ScrollView(this);
LinearLayout root=new LinearLayout(this);
root.setOrientation(LinearLayout.VERTICAL);
root.setPadding(dp(18),dp(18),dp(18),dp(18));
sv.addView(root);
setContentView(sv);
root.addView(texte("Nouveau groupe",22,true,Color.WHITE),lp(-1,-2,0,0,0,0));
etNom=new EditText(this);
etNom.setHint("Nom du groupe");
etNom.setHintTextColor(Color.rgb(150,150,200));
etNom.setTextColor(Color.WHITE);
etNom.setSingleLine(true);
etNom.setBackground(fond(Color.rgb(30,36,60),22));
etNom.setPadding(dp(16),0,dp(16),0);
root.addView(etNom,lp(-1,dp(50),0,dp(14),0,0));
root.addView(texte("Qui peut écrire ?",15,true,Color.rgb(200,190,240)),lp(-1,-2,0,dp(18),0,0));
RadioGroup rg=new RadioGroup(this);
RadioButton rTous=new RadioButton(this);
rTous.setText("Tous les membres");
rTous.setTextColor(Color.WHITE);
rTous.setId(View.generateViewId());
RadioButton rAdmins=new RadioButton(this);
rAdmins.setText("Seulement l'admin");
rAdmins.setTextColor(Color.WHITE);
rAdmins.setId(View.generateViewId());
rg.addView(rTous);
rg.addView(rAdmins);
rTous.setChecked(true);
final int idAdmins=rAdmins.getId();
rg.setOnCheckedChangeListener((g,id)->ecrire=(id==idAdmins)?"admins":"tous");
root.addView(rg,lp(-1,-2,0,dp(6),0,0));
root.addView(texte("Ajouter des membres (tes amis)",15,true,Color.rgb(200,190,240)),lp(-1,-2,0,dp(18),0,0));
listeAmis=new LinearLayout(this);
listeAmis.setOrientation(LinearLayout.VERTICAL);
root.addView(listeAmis,lp(-1,-2,0,dp(6),0,0));
btnCreer=bouton("Créer le groupe",Color.rgb(124,58,237));
btnCreer.setOnClickListener(v->creer());
root.addView(btnCreer,lp(-1,dp(52),0,dp(22),0,0));
chargerAmis();
}
private void chargerAmis(){
db.collection("friend_requests").whereEqualTo("from",moi).whereEqualTo("status","accepted").get()
.addOnSuccessListener(s->{
for(DocumentSnapshot d:s.getDocuments())ajouterAmi(d.getString("to"));
});
db.collection("friend_requests").whereEqualTo("to",moi).whereEqualTo("status","accepted").get()
.addOnSuccessListener(s->{
for(DocumentSnapshot d:s.getDocuments())ajouterAmi(d.getString("from"));
});
}
private void ajouterAmi(final String uid){
if(uid==null||uid.equals(moi)||vus.contains(uid))return;
vus.add(uid);
db.collection("users").document(uid).get().addOnSuccessListener(us->{
String p=us.getString("pseudo");
CheckBox cb=new CheckBox(this);
cb.setText(p==null||p.trim().isEmpty()?"Utilisateur":p);
cb.setTextColor(Color.WHITE);
cases.put(uid,cb);
listeAmis.addView(cb);
});
}
private void creer(){
String nom=etNom.getText().toString().trim();
if(nom.isEmpty()){toast("Donne un nom au groupe.");return;}
List<String> sel=new ArrayList<>();
for(Map.Entry<String,CheckBox> e:cases.entrySet())if(e.getValue().isChecked())sel.add(e.getKey());
if(sel.isEmpty()){toast("Choisis au moins un membre.");return;}
btnCreer.setEnabled(false);
Groupes.creer(moi,nom,sel,ecrire,new Groupes.Retour(){
@Override public void ok(){toast("Groupe créé.");finish();}
@Override public void erreur(String m){toast(m);btnCreer.setEnabled(true);}
});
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
private LinearLayout.LayoutParams lp(int w,int h,int l,int t,int r,int b){
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h);
p.setMargins(l,t,r,b);
return p;
}
private void toast(String m){Toast.makeText(this,m,Toast.LENGTH_SHORT).show();}
private int dp(int v){return(int)(v*getResources().getDisplayMetrics().density+0.5f);}
}
