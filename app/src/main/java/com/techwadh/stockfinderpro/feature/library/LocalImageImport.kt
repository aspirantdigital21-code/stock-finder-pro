package com.techwadh.stockfinderpro.feature.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import com.techwadh.stockfinderpro.feature.studio.ExportPolicy
import kotlinx.coroutines.*
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

internal data class ImportedStill(val file:File,val name:String,val width:Int,val height:Int,val seconds:Int=5)

internal object LocalImageImport {
    suspend fun read(context:Context,uri:Uri,folder:File):ImportedStill=withContext(Dispatchers.IO){
        require(uri.scheme=="content"){"Choose a local image with the system picker."}
        check(folder.isDirectory||folder.mkdirs()){"Image workspace unavailable"}
        check(folder.usableSpace>=ExportPolicy.RESERVE+ImageVideoPolicy.MAX_INPUT_BYTES*2){"Not enough storage for image import"}
        val id=UUID.randomUUID().toString()
        val raw=File(folder,id+".input")
        try{
            val resolver=context.contentResolver
            val name=runCatching{resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{c->
                if(c.moveToFirst())c.getString(0) else null
            }}.getOrNull().orEmpty().take(100).ifBlank{"Local image"}
            resolver.openInputStream(uri)?.use{input->
                FileOutputStream(raw).use{out->
                    val b=ByteArray(64*1024);var copied=0L
                    while(true){
                        ensureActive();val n=input.read(b);if(n<0)break
                        copied+=n;require(copied<=ImageVideoPolicy.MAX_INPUT_BYTES){"Image exceeds 24 MiB"}
                        check(folder.usableSpace>ExportPolicy.RESERVE+n){"Not enough storage"}
                        out.write(b,0,n)
                    }
                    require(copied>0){"Empty image"}
                }
            }?:error("Image unavailable")
            normalize(raw,folder,name)
        }finally{raw.delete()}
    }

    /** Normalize a bounded private file; caller owns the original and session cleanup. */
    suspend fun normalize(raw:File,folder:File,name:String,expectedMime:String?=null,expectedWidth:Int?=null,expectedHeight:Int?=null):ImportedStill=withContext(Dispatchers.IO){
        require(raw.isFile&&raw.length() in 1..ImageVideoPolicy.MAX_INPUT_BYTES)
        check(folder.usableSpace>=ExportPolicy.RESERVE+ImageVideoPolicy.MAX_INPUT_BYTES)
        val normalized=File(folder,UUID.randomUUID().toString()+".jpg")
        var decoded:Bitmap?=null;var oriented:Bitmap?=null;var flattened:Bitmap?=null
        var ok=false
        try{
            val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
            BitmapFactory.decodeFile(raw.absolutePath,bounds)
            require(ImageVideoPolicy.validInput(bounds.outWidth,bounds.outHeight,bounds.outMimeType)){"Unsupported image or excessive dimensions. Choose JPEG, PNG or WebP."}
            require((expectedMime==null||bounds.outMimeType==expectedMime)&&(expectedWidth==null||bounds.outWidth==expectedWidth)&&(expectedHeight==null||bounds.outHeight==expectedHeight)){"Original image metadata mismatch"}
            val options=BitmapFactory.Options().apply{
                inSampleSize=ImageVideoPolicy.sampleSize(bounds.outWidth,bounds.outHeight)
                inPreferredConfig=Bitmap.Config.ARGB_8888
            }
            val image=BitmapFactory.decodeFile(raw.absolutePath,options)?:error("Image decoding failed")
            decoded=image
            require(maxOf(image.width,image.height)<=ImageVideoPolicy.MAX_EDGE){"Decoded image exceeds size limit"}
            val exif=if(bounds.outMimeType=="image/jpeg")runCatching{ExifInterface(raw.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION,1)}.getOrDefault(1) else 1
            val matrix=Matrix()
            when(exif){
                2->matrix.setScale(-1f,1f)
                3->matrix.setRotate(180f)
                4->matrix.setScale(1f,-1f)
                5->{matrix.setRotate(90f);matrix.postScale(-1f,1f)}
                6->matrix.setRotate(90f)
                7->{matrix.setRotate(-90f);matrix.postScale(-1f,1f)}
                8->matrix.setRotate(-90f)
            }
            val upright=if(matrix.isIdentity)image else Bitmap.createBitmap(image,0,0,image.width,image.height,matrix,true)
            oriented=upright
            val opaque=Bitmap.createBitmap(upright.width,upright.height,Bitmap.Config.ARGB_8888)
            flattened=opaque
            Canvas(opaque).apply{drawColor(Color.BLACK);drawBitmap(upright,0f,0f,null)}
            ensureActive()
            FileOutputStream(normalized).use{out->check(opaque.compress(Bitmap.CompressFormat.JPEG,92,out)){"Could not normalize image"}}
            check(normalized.length()>0&&normalized.length()<=ImageVideoPolicy.MAX_INPUT_BYTES){"Invalid normalized image"}
            ensureActive()
            ok=true
            ImportedStill(normalized,name,opaque.width,opaque.height)
        }finally{
            listOfNotNull(decoded,oriented,flattened).distinct().forEach{it.recycle()}
            if(!ok)normalized.delete()
        }
    }
}
