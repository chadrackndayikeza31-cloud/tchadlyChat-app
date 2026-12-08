package com.chadrack.tchadlychat;import com.google.firebase.auth.FirebaseAuth;import com.google.firebase.firestore.DocumentSnapshot;import java.util.Map;
public class Confidentialite{
public static final String TOUS="tous",PERSONNE="personne";
public static final String VILLE="ville",NAISSANCE="dateNaissance",EN_LIGNE="enLigne";public static String valeur(DocumentSnapshot owner,String champ){
Object o=owner==null?null:owner.get("visibilite");
if(o instanceof Map){Object v=((Map<?,?>)o).get(champ);if(v instanceof String)return (String)v;}return TOUS;
}
public static boolean visible(DocumentSnapshot owner,String champ){
if(owner==null)return false;FirebaseAuth a=FirebaseAuth.getInstance();
if(a.getCurrentUser()!=null&&a.getCurrentUser().getUid().equals(owner.getId()))return true;return TOUS.equals(valeur(owner,champ));
}
public static String lire(DocumentSnapshot owner,String champ){
if(!visible(owner,champ))return null;Object v=owner.get(champ);
return v instanceof String?(String)v:null;
}
}
