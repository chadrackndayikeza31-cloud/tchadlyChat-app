package com.chadrack.tchadlychat;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
public class Groupes{
public interface Retour{void ok();void erreur(String msg);}
private static FirebaseFirestore db(){return FirebaseFirestore.getInstance();}
public static void creer(String admin,String nom,List<String> autres,String ecrire,final Retour r){
List<String> membres=new ArrayList<>();
membres.add(admin);
for(String u:autres)if(u!=null&&!u.equals(admin)&&!membres.contains(u))membres.add(u);
Map<String,Object> m=new HashMap<>();
m.put("nom",nom.trim());
m.put("admin",admin);
m.put("membres",membres);
m.put("ecrire","admins".equals(ecrire)?"admins":"tous");
m.put("createdAt",Timestamp.now());
db().collection("groups").add(m)
.addOnSuccessListener(ref->r.ok())
.addOnFailureListener(e->r.erreur("Création impossible."));
}
public static void quitter(String gid,String moi,final Retour r){
db().collection("groups").document(gid).get().addOnSuccessListener(d->{
if(!d.exists()){r.erreur("Groupe introuvable.");return;}
List<?> membres=(List<?>)d.get("membres");
int n=membres==null?0:membres.size();
if(moi.equals(d.getString("admin"))){
if(n<=1){
supprimer(gid,moi,r);
}else{
r.erreur("Nomme d'abord un autre admin avant de quitter.");
}
return;
}
db().collection("groups").document(gid)
.update("membres",FieldValue.arrayRemove(moi))
.addOnSuccessListener(v->r.ok())
.addOnFailureListener(e->r.erreur("Impossible de quitter."));
}).addOnFailureListener(e->r.erreur("Groupe introuvable."));
}
public static void supprimer(String gid,String moi,final Retour r){
db().collection("groups").document(gid).get().addOnSuccessListener(d->{
if(!d.exists()){r.erreur("Groupe introuvable.");return;}
if(!moi.equals(d.getString("admin"))){r.erreur("Seul l'admin peut supprimer le groupe.");return;}
db().collection("groups").document(gid).delete()
.addOnSuccessListener(v->r.ok())
.addOnFailureListener(e->r.erreur("Suppression impossible."));
}).addOnFailureListener(e->r.erreur("Groupe introuvable."));
}
}
