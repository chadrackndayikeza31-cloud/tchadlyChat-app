package com.chadrack.tchadlychat;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.TimeUnit;
public class AiAide{
private static final String SERVEUR="https://tchadlychat-server.onrender.com/ai-help";
public interface Retour{void ok(String reponse);void erreur(String msg);}
public static void demander(final String question,final Retour retour){
new Thread(()->{
try{
if(FirebaseAuth.getInstance().getCurrentUser()==null){retour.erreur("Connecte-toi d'abord.");return;}
String token=Tasks.await(FirebaseAuth.getInstance().getCurrentUser().getIdToken(false),20,TimeUnit.SECONDS).getToken();
JSONObject body=new JSONObject();
body.put("question",question);
byte[] b=body.toString().getBytes("UTF-8");
HttpURLConnection c=(HttpURLConnection)new URL(SERVEUR).openConnection();
c.setRequestMethod("POST");
c.setConnectTimeout(20000);
c.setReadTimeout(60000);
c.setDoOutput(true);
c.setRequestProperty("Content-Type","application/json; charset=UTF-8");
c.setRequestProperty("Authorization","Bearer "+token);
c.setFixedLengthStreamingMode(b.length);
try(OutputStream o=c.getOutputStream()){o.write(b);}
int code=c.getResponseCode();
InputStream in=code>=200&&code<300?c.getInputStream():c.getErrorStream();
StringBuilder sb=new StringBuilder();
if(in!=null){
byte[] buf=new byte[4096];int n;
while((n=in.read(buf))!=-1)sb.append(new String(buf,0,n,"UTF-8"));
in.close();
}
c.disconnect();
JSONObject r=new JSONObject(sb.toString());
if(code>=200&&code<300&&r.optBoolean("success",false))retour.ok(r.optString("reponse"));
else retour.erreur(r.optString("error","Réponse indisponible."));
}catch(Exception e){
retour.erreur("Connexion impossible.");
}
}).start();
}
}
