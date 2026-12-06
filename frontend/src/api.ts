export type User={id:number;username:string;displayName:string;role:'ADMIN'|'STUDENT'|'TEACHER';department:string};
export type Resource={id:number;code:string;name:string;kind:'LAB'|'EQUIPMENT';category:string;location:string;capacity:number;status:'ACTIVE'|'MAINTENANCE';description:string;features:string};
export type Reservation={id:number;resourceId:number;resourceName:string;resourceCode:string;kind:'LAB'|'EQUIPMENT';location:string;userId:number;displayName:string;department:string;startAt:string;endAt:string;purpose:string;participants:number;status:string;reviewNote?:string;createdAt:string};
export type Page<T>={items:T[];total:number;page:number;pageSize:number};
export type Dashboard={stats:{availableLabs:number;availableEquipment:number;myUpcoming:number;pending:number};trend:{day:string;total:number}[];upcoming:Reservation[];today:string;resourceCount:number};
let csrf='';
export class ApiError extends Error {constructor(message:string,public status:number){super(message);}}
export async function refreshCsrf(){const res=await fetch('/api/auth/csrf',{credentials:'same-origin'});if(!res.ok)throw new ApiError('无法连接服务器',res.status);csrf=(await res.json()).token;}
export async function api<T>(path:string,init:RequestInit={}):Promise<T>{
 const write=init.method && !['GET','HEAD'].includes(init.method);
 if(write&&!csrf)await refreshCsrf();
 const response=await fetch('/api'+path,{...init,credentials:'same-origin',headers:{...(init.body?{'Content-Type':'application/json'}:{}),...(write?{'X-XSRF-TOKEN':csrf}:{}),...init.headers}});
 if(!response.ok){let message='请求失败，请稍后重试';try{message=(await response.json()).message||message;}catch{/* Non-JSON proxy failure. */}if(response.status===401&&!path.startsWith('/auth/login'))window.dispatchEvent(new Event('session-expired'));throw new ApiError(message,response.status);}
 return response.json();
}
export const send=<T,>(path:string,body:unknown,method='POST')=>api<T>(path,{method,body:JSON.stringify(body)});
export const dateISO=(date=new Date())=>`${date.getFullYear()}-${String(date.getMonth()+1).padStart(2,'0')}-${String(date.getDate()).padStart(2,'0')}`;
export const time=(value:string)=>value.slice(11,16);
export const shortDate=(value:string)=>`${Number(value.slice(5,7))}月${Number(value.slice(8,10))}日`;
export const dayLabel=(value:string)=>new Date(value+'T12:00:00').toLocaleDateString('zh-CN',{weekday:'long'});
export const statusLabels:Record<string,string>={PENDING:'待审批',APPROVED:'已批准',REJECTED:'已驳回',CANCELLED:'已取消',BORROWED:'使用中',RETURNED:'已归还',FINISHED:'已结束'};
export function effectiveStatus(r:Reservation){return r.status==='APPROVED'&&new Date(r.endAt)<new Date()?'FINISHED':r.status;}
