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
purgerMessages(gid,()->db().collection("groups").document(gid).delete()
.addOnSuccessListener(v->r.ok())
.addOnFailureListener(e->r.erreur("Suppression impossible."))); 
}).addOnFailureListener(e->r.erreur("Groupe introuvable."));
}
public static void ajouterMembre(String gid,String moi,String uid,final Retour r){
db().collection("groups").document(gid).get().addOnSuccessListener(d->{
if(!d.exists()){r.erreur("Groupe introuvable.");return;}
if(!moi.equals(d.getString("admin"))){r.erreur("Seul l'admin peut ajouter.");return;}
db().collection("groups").document(gid).update("membres",FieldValue.arrayUnion(uid))
.addOnSuccessListener(v->r.ok())
.addOnFailureListener(e->r.erreur("Ajout impossible."));
}).addOnFailureListener(e->r.erreur("Groupe introuvable."));
}
public static void retirerMembre(String gid,String moi,String uid,final Retour r){
db().collection("groups").document(gid).get().addOnSuccessListener(d->{
if(!d.exists()){r.erreur("Groupe introuvable.");return;}
if(!moi.equals(d.getString("admin"))){r.erreur("Seul l'admin peut retirer.");return;}
if(moi.equals(uid)){r.erreur("Utilise « Quitter » pour toi-même.");return;}
db().collection("groups").document(gid).update("membres",FieldValue.arrayRemove(uid))
.addOnSuccessListener(v->r.ok())
.addOnFailureListener(e->r.erreur("Retrait impossible."));
}).addOnFailureListener(e->r.erreur("Groupe introuvable."));
}
public static void transfererAdmin(String gid,String moi,String uid,final Retour r){
db().collection("groups").document(gid).get().addOnSuccessListener(d->{
if(!d.exists()){r.erreur("Groupe introuvable.");return;}
if(!moi.equals(d.getString("admin"))){r.erreur("Seul l'admin peut transférer.");return;}
List<?> membres=(List<?>)d.get("membres");
if(membres==null||!membres.contains(uid)){r.erreur("Cette personne n'est pas membre.");return;}
db().collection("groups").document(gid).update("admin",uid)
.addOnSuccessListener(v->r.ok())
.addOnFailureListener(e->r.erreur("Transfert impossible."));
}).addOnFailureListener(e->r.erreur("Groupe introuvable."));
}
private static void purgerMessages(final String gid,final Runnable suite){
db().collection("group_messages").document(gid).collection("messages").get().addOnSuccessListener(s->{
com.google.firebase.firestore.WriteBatch lot=db().batch();
int n=0;
for(DocumentSnapshot m:s.getDocuments()){
lot.delete(m.getReference());
n++;
if(n>=400)break;
}
lot.commit().addOnCompleteListener(t->{
if(s.size()>400){purgerMessages(gid,suite);}else{suite.run();}
});
}).addOnFailureListener(e->suite.run());
}
public static void renommer(String gid,String moi,String nouveauNom,final Retour r){
String n=nouveauNom==null?"":nouveauNom.trim();
if(n.isEmpty()||n.length()>60){r.erreur("Nom vide ou trop long (60 caractères max).");return;}
db().collection("groups").document(gid).get().addOnSuccessListener(d->{
if(!d.exists()){r.erreur("Groupe introuvable.");return;}
if(!moi.equals(d.getString("admin"))){r.erreur("Seul l'admin peut renommer le groupe.");return;}
db().collection("groups").document(gid).update("nom",n)
.addOnSuccessListener(v->r.ok())
.addOnFailureListener(e->r.erreur("Renommage impossible."));
}).addOnFailureListener(e->r.erreur("Groupe introuvable."));
}
}
