package com.example.ums;
import org.junit.Test;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;
public class AccessAndSearchTest {
 @Test public void adminCanManageAndGrade(){AccessPolicy p=new RolePolicy(RolePolicy.Role.ADMIN);assertTrue(p.allows(RolePolicy.Action.MANAGE));assertTrue(p.allows(RolePolicy.Action.GRADE));}
 @Test public void teacherCannotManageButCanGrade(){AccessPolicy p=new RolePolicy(RolePolicy.Role.TEACHER);assertFalse(p.allows(RolePolicy.Action.MANAGE));assertTrue(p.allows(RolePolicy.Action.GRADE));assertTrue(p.allows(RolePolicy.Action.VIEW));}
 @Test public void kazakhAndRussianSearchIgnoresCase(){List<Student> p=Arrays.asList(new Student(1,"Әсел","Қасымова","a","IT",1),new Student(2,"Елена","Иванова","b","IT",1));assertEquals("Әсел",NameSearch.find(p,"әСЕЛ",true).get(0).getFirstName());assertEquals("Елена",NameSearch.find(p,"ИВАНОВА",true).get(0).getFirstName());assertTrue(NameSearch.find(p,"жоқ",true).isEmpty());}
 @Test public void sortReversesNames(){List<Teacher> p=Arrays.asList(new Teacher(1,"А","Беков","a","IT"),new Teacher(2,"Б","Асанов","b","IT"));assertEquals("Асанов",NameSearch.find(p,"",true).get(0).getLastName());assertEquals("Беков",NameSearch.find(p,"",false).get(0).getLastName());}
 @Test public void logoutRemovesPermissions(){Session.login(RolePolicy.Role.ADMIN);assertTrue(Session.canManage());Session.logout();assertFalse(Session.canManage());assertFalse(Session.isLoggedIn());}
 @Test public void saltedHashesDependOnSalt(){char[] p="example".toCharArray();byte[] a=new byte[16],b=new byte[16];b[0]=1;assertArrayEquals(PasswordHasher.hash(p,a,1000),PasswordHasher.hash(p,a,1000));assertFalse(Arrays.equals(PasswordHasher.hash(p,a,1000),PasswordHasher.hash(p,b,1000)));}
}
