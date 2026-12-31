package com.geverna.presentation.ui.studio
fun main() {
    fun reasons(a:Boolean=true,f:Boolean=true,abi:Boolean=true,low:Boolean=false,t:Int?=0,r:Long=2000000000,s:Long=100,p:Long?=50)=InitializationReadiness.blockers(a,f,abi,low,t,r,s,p)
    check(reasons().size==4)
    check(reasons(a=false).size==5)
    check(reasons(f=false).size==5)
    check(reasons(abi=false).size==5)
    check(reasons(low=true).size==5)
    check(reasons(t=null).size==5)
    check(reasons(t=3).size==5)
    check(reasons(r=0).size==5)
    check(reasons(s=49).size==5)
    check(reasons(p=null).size==5)
    check(reasons(p=0).size==5)
    check(InitializationReadiness.report(reasons()).contains("Initialization: NOT RUN"))
    println("12/12 checks passed")
}
