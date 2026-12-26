package com.chadrack.tchadlychat;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import java.io.OutputStream;
public class Telechargement{
public static boolean enregistrerImage(Context c,String base64){
try{
byte[] b=Base64.decode(base64,Base64.DEFAULT);
ContentValues v=new ContentValues();
v.put(MediaStore.Images.Media.DISPLAY_NAME,"TchadlyChat_"+System.currentTimeMillis()+".jpg");
v.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");
if(Build.VERSION.SDK_INT>=29){
v.put(MediaStore.Images.Media.RELATIVE_PATH,Environment.DIRECTORY_PICTURES+"/TchadlyChat");
v.put(MediaStore.Images.Media.IS_PENDING,1);
}
Uri uri=c.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v);
if(uri==null)return false;
try(OutputStream os=c.getContentResolver().openOutputStream(uri)){
if(os==null)return false;
os.write(b);
}
if(Build.VERSION.SDK_INT>=29){
ContentValues fin=new ContentValues();
fin.put(MediaStore.Images.Media.IS_PENDING,0);
c.getContentResolver().update(uri,fin,null,null);
}
return true;
}catch(Exception e){
return false;
}
}
}
