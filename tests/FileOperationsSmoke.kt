package com.uuoxz.webinspector
import java.io.*
fun main(){
 var n=0
 fun check(name:String,ok:Boolean){require(ok){name};n++;println("PASS $name")}
 check("unicode file name",FileOperations.validateName("Тест 1.txt")=="Тест 1.txt")
 for(s in listOf("..",".","a/b","a\\b","\u0000"," ","x\n"," a"))check("invalid name ${s.toByteArray().joinToString()}",runCatching{FileOperations.validateName(s)}.isFailure)
 val bytes=ByteArray(100001){it.toByte()};val out=ByteArrayOutputStream();check("binary copy",FileOperations.copy(bytes.inputStream(),out,bytes.size.toLong())==bytes.size.toLong()&&out.toByteArray().contentEquals(bytes))
 check("over limit rejected",runCatching{FileOperations.copy(bytes.inputStream(),ByteArrayOutputStream(),100)}.isFailure)
 check("empty file",FileOperations.copy(ByteArray(0).inputStream(),ByteArrayOutputStream(),0)==0L)
 println("$n/$n file core checks passed")
}
