let user, csrf, equipment = [], reservations = [], reportRows = [];
let activeView = 'catalog';
const $ = selector => document.querySelector(selector);
const escapeHtml = value => String(value ?? '').replace(/[&<>"']/g, char => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[char]));
const dateText = value => value ? new Date(value).toLocaleString('es-PE', {dateStyle:'short',timeStyle:'short'}) : '—';
function notify(message, error = false) {
    $('#notice').textContent = message; $('#notice').className = error ? 'error' : ''; $('#notice').hidden = false;
    clearTimeout(notify.timer); notify.timer = setTimeout(() => $('#notice').hidden = true, 6500);
}
async function token() { csrf = await (await fetch('/api/csrf')).json(); }
async function api(path, body, form = false) {
    const options = {headers:{}};
    if (body !== undefined) {
        options.method = 'POST'; options.headers[csrf.header] = csrf.token;
        options.headers['Content-Type'] = form ? 'application/x-www-form-urlencoded' : 'application/json';
        options.body = form ? new URLSearchParams(body) : JSON.stringify(body);
    }
    const response = await fetch('/api' + path, options);
    if (!response.ok) {
        if (response.status === 401 && path !== '/login') showLogin();
        const data = await response.json().catch(() => ({}));
        throw new Error(data.message || ({401:'Usuario o contraseña incorrectos.',403:'Acceso denegado. Reingresa si tu sesión expiró.'}[response.status]) || 'No se pudo completar la operación. Revisa los datos.');
    }
    const raw = await response.text(); return raw ? JSON.parse(raw) : null;
}
function showLogin() {
    user = null;
    $('#waitlist-rows').replaceChildren();
    $('#alerts-list').replaceChildren();
    $('#notice').hidden = true;
    $("#workspace").hidden = true; $("#login-view").hidden = false; $("#modal").close();
}
async function signedIn() {
    user = await api('/me'); await token();
    $('#login-view').hidden = true; $('#workspace').hidden = false;
    $('#user-name').textContent = user.NAME; $('#user-role').textContent = user.ROLE;
    document.querySelectorAll('[data-admin]').forEach(el => el.hidden = user.ROLE !== 'ENCARGADO');
    const waitNav = $('[data-view=waitlist]');
    waitNav.hidden = false;
    waitNav.textContent = user.ROLE === 'ENCARGADO' ? 'Gestión de lista de espera' : 'Mi lista de espera';
    $('#waitlist-title').textContent = waitNav.textContent;
    await showView('catalog');
}
async function showView(view) {
    activeView = view;
    document.querySelectorAll('.view').forEach(el => el.hidden = el.id !== view);
    document.querySelectorAll('[data-view]').forEach(el => el.classList.toggle('active', el.dataset.view === view));
    if (view === 'calendar') await loadCalendar();
    if (view === 'waitlist') await loadWaitlist();
    if (view === 'alerts') await loadAlerts();
    if (view === 'renewals') await loadRenewals();
    if (view === 'dashboard') await loadDashboard();
    if (view === 'maintenance') await loadMaintenance();
    if (view === 'audit') await loadAudit();
    if (view === 'catalog') await loadEquipment(false);
    if (view === 'equipment') await inventory();
    if (view === 'mine' || view === 'manage') await loadReservations();
    if (view === 'report') await loadReport();
}
function statusPill(status) {
    const color = ['PENDIENTE','PRESTADO','MANTENIMIENTO'].includes(status) ? 'amber' : ['RECHAZADA','CANCELADA','VENCIDO'].includes(status) ? 'red' : '';
    return `<span class="pill ${color}">${escapeHtml(status)}</span>`;
}
async function loadEquipment(filtered) {
    const interval = new URLSearchParams(new FormData($('#availability')));
    const query = filtered ? '?' + interval : '';
    const actor = user;
    const result = await api('/equipment' + query);
    if (user !== actor) return;
    equipment = result;
    $('#equipment-count').textContent = equipment.length + ' equipos';
    $('#equipment-cards').innerHTML = equipment.map(e => {
        const available = filtered ? e.AVAILABLE : e.STATE === 'OPERATIVO';
        const join = filtered && !available && user.ROLE === 'ESTUDIANTE';
        const detail = filtered ? (e.waitlist_count + ' en espera para este horario') : 'Consulta un horario antes de reservar';
        const action = join ? `<button data-join="${e.ID}" data-start="${escapeHtml(interval.get('start'))}" data-end="${escapeHtml(interval.get('end'))}">Unirse a la lista de espera</button>` : '';
        return `<article class="card"><div class="equipment-top"><span class="equipment-code">${escapeHtml(e.CODE)}</span>${statusPill(e.STATE === 'MANTENIMIENTO' ? e.STATE : filtered ? (available ? 'DISPONIBLE' : 'RESERVADO') : 'OPERATIVO')}</div><div class="card-body"><h2>${escapeHtml(e.NAME)}</h2><p>${escapeHtml(e.CATEGORY)}</p><small class="muted">${detail}</small><button data-reserve="${e.ID}" ${available ? '' : 'disabled'} ${join ? 'hidden' : ''}>Solicitar reserva</button>${action}</div></article>`;
    }).join('') || '<div class="empty">No hay equipos registrados.</div>';
}
function openModal(title, html, submit) {
    $('#modal-title').textContent = title; $('#modal-form').innerHTML = html + '<button type="submit">Guardar</button>';
    $('#modal-form').onsubmit = async event => {
        event.preventDefault(); const button = event.submitter; button.disabled = true;
        try { await submit(new FormData(event.target)); $('#modal').close(); notify('Operación guardada.'); await showView(activeView); }
        catch (error) { notify(error.message, true); }
        finally { button.disabled = false; }
    };
    $('#modal').showModal();
}
function reserve(id) {
    const item = equipment.find(e => e.ID === id);
    const interval = new FormData($('#availability'));
    openModal('Reservar ' + item.NAME, `<p>${escapeHtml(item.CODE)} · ${escapeHtml(item.CATEGORY)}</p><label>Inicio<input name="start" type="datetime-local" value="${escapeHtml(interval.get('start'))}" required></label><label>Fin<input name="end" type="datetime-local" value="${escapeHtml(interval.get('end'))}" required></label><label>Motivo<textarea name="reason" maxlength="500" required rows="3"></textarea></label>`, async form => {
        await api('/reservations', {equipmentId:id, ...Object.fromEntries(form)});
    });
}
function rowsHtml(rows, actions = false) {
    if (!rows.length) return '<div class="empty">No hay registros para mostrar.</div>';
    return `<div class="table-wrap"><table><thead><tr><th>Solicitud / equipo</th><th>Estudiante</th><th>Horario</th><th>Estado</th><th>Detalle${actions ? ' / acciones' : ''}</th></tr></thead><tbody>${rows.map(r => {
        const overdue = r.STATUS === 'PRESTADO' && new Date(r.ENDS_AT) < new Date();
        let buttons = '';
        if (actions && activeView === 'mine' && ['PENDIENTE','APROBADA'].includes(r.STATUS) && new Date(r.STARTS_AT)>new Date()) buttons = `<button class="secondary" data-action="cancel" data-id="${r.ID}">Cancelar</button>`;
        if (actions && activeView === 'mine' && r.STATUS === 'PRESTADO' && new Date(r.ENDS_AT)>new Date()) buttons += `<button data-renew="${r.ID}" data-end="${escapeHtml(r.ENDS_AT)}">Solicitar renovación</button>`;
        if (actions && activeView === 'manage') {
            if (r.STATUS === 'PENDIENTE') buttons = `<button data-action="approve" data-id="${r.ID}">Aprobar</button><button class="danger" data-action="reject" data-id="${r.ID}">Rechazar</button>`;
            if (r.STATUS === 'APROBADA') buttons = `<button data-action="deliver" data-id="${r.ID}">Registrar entrega</button>`;
            if (r.STATUS === 'PRESTADO') buttons = `<button data-action="return" data-id="${r.ID}">Registrar devolución</button>`;
        }
        return `<tr><td><strong>#${r.ID} · ${escapeHtml(r.EQUIPMENT_NAME)}</strong><small>${escapeHtml(r.CODE)}</small></td><td>${escapeHtml(r.STUDENT_NAME)}</td><td>${dateText(r.STARTS_AT)}<small>Hasta ${dateText(r.ENDS_AT)}</small></td><td>${statusPill(overdue?'VENCIDO':r.STATUS)}</td><td>${escapeHtml(r.REASON)}${r.DECISION_NOTE ? '<small>Decisión: '+escapeHtml(r.DECISION_NOTE)+'</small>':''}${r.DELIVERED_AT ? '<small>Entrega: '+dateText(r.DELIVERED_AT)+' · '+escapeHtml(r.INITIAL_CONDITION)+'</small>':''}${r.RETURNED_AT ? '<small>Devolución: '+dateText(r.RETURNED_AT)+' · '+escapeHtml(r.FINAL_CONDITION)+'</small>':''}<div>${buttons}</div></td></tr>`;
    }).join('')}</tbody></table></div>`;
}
async function loadReservations() {
    const admin = activeView === 'manage'; reservations = await api(admin ? '/admin/reservations' : '/reservations');
    const status = $('#manage-status').value;
    $(admin ? '#all-reservations' : '#my-reservations').innerHTML = rowsHtml(reservations.filter(r => !admin || !status || r.STATUS === status), true);
}
function action(id, action) {
    const titles = {cancel:'Cancelar reserva',approve:'Aprobar solicitud',reject:'Rechazar solicitud',deliver:'Registrar entrega',return:'Registrar devolución'};
    let fields = `<p>Solicitud #${id}. Confirma la operación.</p>`;
    if (['reject','deliver','return'].includes(action)) fields += `<label>${action === 'reject' ? 'Motivo del rechazo' : 'Condición del equipo'}<textarea name="note" maxlength="500" required rows="3"></textarea></label>`;
    if (action === 'return') fields += '<label class="check"><input type="checkbox" name="damaged">El equipo requiere mantenimiento</label>';
    openModal(titles[action], fields, async form => {
        const path = action === 'cancel' ? `/reservations/${id}/cancel` : `/admin/reservations/${id}/${action}`;
        await api(path,{note:form.get('note') || '',damaged:form.has('damaged')});
    });
}
async function inventory() {
    equipment = await api('/equipment');
    $('#inventory').innerHTML = `<div class="table-wrap"><table><thead><tr><th>Código</th><th>Equipo</th><th>Categoría</th><th>Ubicación / serie</th><th>Estado</th><th>Acción</th></tr></thead><tbody>${equipment.map(e=>`<tr><td>${escapeHtml(e.CODE)}</td><td>${escapeHtml(e.NAME)}</td><td>${escapeHtml(e.CATEGORY)}</td><td>${escapeHtml(e.LOCATION)}<small>${escapeHtml(e.SERIAL_NUMBER)}</small></td><td>${statusPill(e.STATE)}</td><td><button class="secondary" data-edit="${e.ID}">Editar</button><button class="secondary" data-history="${e.ID}">Historial</button></td></tr>`).join('')}</tbody></table></div>`;
}
function editEquipment(id) {
    const e = equipment.find(e=>e.ID===id) || {};
    openModal(id ? 'Editar equipo' : 'Agregar equipo', `<label>Código<input name="code" maxlength="40" value="${escapeHtml(e.CODE)}" required></label><label>Nombre<input name="name" maxlength="120" value="${escapeHtml(e.NAME)}" required></label><label>Categoría<input name="category" maxlength="80" value="${escapeHtml(e.CATEGORY)}" required></label><label>Ubicación<input name="location" maxlength="120" value="${escapeHtml(e.LOCATION)}"></label><label>Número de serie<input name="serialNumber" maxlength="100" value="${escapeHtml(e.SERIAL_NUMBER)}"></label><label>Estado<select name="state"><option ${e.STATE==='OPERATIVO'?'selected':''}>OPERATIVO</option><option ${e.STATE==='MANTENIMIENTO'?'selected':''}>MANTENIMIENTO</option></select></label>`, async form => api('/admin/equipment',{id:id || null,...Object.fromEntries(form)}));
}
async function loadReport() {
    const query = new URLSearchParams();
    for (const [key,value] of new FormData($('#report-filter'))) if (value) query.set(key,value);
    const report = await api('/admin/report?' + query); reportRows = report.rows;
    $('#report-summary').innerHTML = [[report.total,'Registros'],[report.open,'Préstamos abiertos'],[report.overdue,'Vencidos']].map(([value,label])=>`<div class="stat"><strong>${value}</strong><span>${label}</span></div>`).join('');
    $('#report-rows').innerHTML = rowsHtml(report.rows);
}
function exportCsv() {
    const cells = value => '"' + String(value ?? '').replace(/^[=+@-]/,"'$&").replaceAll('"','""') + '"';
    const lines = [['ID','Equipo','Estudiante','Inicio','Fin','Estado'],...reportRows.map(r=>[r.ID,r.EQUIPMENT_NAME,r.STUDENT_NAME,r.STARTS_AT,r.ENDS_AT,r.STATUS])];
    const url = URL.createObjectURL(new Blob(['\ufeff'+lines.map(row=>row.map(cells).join(',')).join('\r\n')],{type:'text/csv;charset=utf-8'}));
    const a = document.createElement('a'); a.href=url; a.download='labprestamo-reporte.csv'; a.click(); URL.revokeObjectURL(url);
}
$('#login-form').onsubmit = async event => {
    event.preventDefault(); event.submitter.disabled = true;
    try { await token(); await api('/login',Object.fromEntries(new FormData(event.target)),true); event.target.reset(); await signedIn(); }
    catch(error) { notify(error.message,true); } finally { event.submitter.disabled=false; }
};
$('#logout').onclick = async () => { try { await api('/logout',{}); showLogin(); await token(); } catch(e) { notify(e.message,true); } };
$('#close-modal').onclick = () => $('#modal').close();
$('#availability').onsubmit = event => { event.preventDefault(); loadEquipment(true).catch(e=>notify(e.message,true)); };
$('#clear-filter').onclick = () => { $('#availability').reset(); loadEquipment(false).catch(e=>notify(e.message,true)); };
$('#report-filter').onsubmit = event => { event.preventDefault(); loadReport().catch(e=>notify(e.message,true)); };
$('#manage-status').onchange = () => loadReservations().catch(e=>notify(e.message,true));
$('#new-equipment').onclick = () => editEquipment(null);
$('#export').onclick = exportCsv;
document.addEventListener('click', event => {
    const b = event.target.closest('button'); if (!b) return;
    if (b.dataset.view) showView(b.dataset.view).catch(e=>notify(e.message,true));
    if (b.dataset.reserve) reserve(Number(b.dataset.reserve));
    if (b.dataset.edit) editEquipment(Number(b.dataset.edit));
    if (b.dataset.action) action(Number(b.dataset.id),b.dataset.action);
});
$('#today').textContent = new Date().toLocaleDateString('es-PE',{dateStyle:'long'});
(async () => { try { await token(); await signedIn(); } catch { showLogin(); } })();


async function loadDashboard() {
    const d = await api('/admin/dashboard');
    const items = [
        [d.equipmentTotal,'Equipos registrados'],[d.equipmentOperational,'Operativos'],
        [d.equipmentMaintenance,'En mantenimiento'],[d.pendingReservations,'Solicitudes pendientes'],
        [d.activeLoans,'Préstamos activos'],[d.overdueLoans,'Préstamos vencidos'],[d.openIncidents,'Incidencias abiertas']
    ];
    $('#dashboard-stats').innerHTML = items.map(([v,l])=>`<div class="stat"><strong>${v}</strong><span>${l}</span></div>`).join('');
}
async function loadMaintenance() {
    const rows = await api('/maintenance');
    $('#maintenance-list').innerHTML = rows.length ? `<div class="table-wrap"><table><thead><tr><th>Equipo</th><th>Incidencia</th><th>Prioridad</th><th>Estado</th><th>Reportado por</th><th>Acción</th></tr></thead><tbody>${rows.map(r=>`<tr><td><strong>${escapeHtml(r.CODE)} · ${escapeHtml(r.EQUIPMENT_NAME)}</strong></td><td>${escapeHtml(r.TITLE)}<small>${escapeHtml(r.DESCRIPTION)}</small>${r.RESOLUTION?'<small>Resolución: '+escapeHtml(r.RESOLUTION)+'</small>':''}</td><td>${statusPill(r.PRIORITY)}</td><td>${statusPill(r.STATUS)}</td><td>${escapeHtml(r.REPORTER_NAME)}<small>${dateText(r.CREATED_AT)}</small></td><td>${user.ROLE==='ENCARGADO' && r.STATUS!=='RESUELTO'?`<button data-maintenance="${r.ID}" data-next="${r.STATUS==='ABIERTO'?'EN_PROCESO':'RESUELTO'}">${r.STATUS==='ABIERTO'?'Iniciar':'Resolver'}</button>`:'—'}</td></tr>`).join('')}</tbody></table></div>`:'<div class="empty">No hay incidencias registradas.</div>';
}
async function reportIncident() {
    const items = await api('/equipment');
    openModal('Reportar incidencia', `<label>Equipo<select name="equipmentId" required>${items.map(e=>`<option value="${e.ID}">${escapeHtml(e.CODE)} · ${escapeHtml(e.NAME)}</option>`).join('')}</select></label><label>Título<input name="title" maxlength="140" required></label><label>Descripción<textarea name="description" maxlength="1000" required rows="4"></textarea></label><label>Prioridad<select name="priority"><option>BAJA</option><option selected>MEDIA</option><option>ALTA</option><option>CRITICA</option></select></label>`, async form => {
        await api('/maintenance',{equipmentId:Number(form.get('equipmentId')),title:form.get('title'),description:form.get('description'),priority:form.get('priority')});
    });
}
async function updateIncident(id,next) {
    let resolution = '';
    if(next==='RESUELTO') resolution = prompt('Describe la solución aplicada:') || '';
    if(next==='RESUELTO' && !resolution.trim()) return;
    await api(`/admin/maintenance/${id}`,{status:next,resolution});
    notify('Incidencia actualizada.'); await loadMaintenance();
}
async function loadAudit() {
    const rows = await api('/admin/audit');
    $('#audit-list').innerHTML = rows.length ? `<div class="table-wrap"><table><thead><tr><th>Fecha</th><th>Usuario</th><th>Acción</th><th>Entidad</th><th>Detalle</th></tr></thead><tbody>${rows.map(r=>`<tr><td>${dateText(r.CREATED_AT)}</td><td>${escapeHtml(r.USERNAME)}</td><td>${escapeHtml(r.ACTION)}</td><td>${escapeHtml(r.ENTITY_TYPE)} #${escapeHtml(r.ENTITY_ID)}</td><td>${escapeHtml(r.DETAIL)}</td></tr>`).join('')}</tbody></table></div>`:'<div class="empty">Aún no hay eventos de auditoría.</div>';
}
$('#new-incident').onclick = () => reportIncident();
document.addEventListener('click', event => {
    const b = event.target.closest('button'); if (!b) return;
    if (b.dataset.maintenance) updateIncident(Number(b.dataset.maintenance),b.dataset.next).catch(e=>notify(e.message,true));
});

function localDate(date) { return `${date.getFullYear()}-${String(date.getMonth()+1).padStart(2,'0')}-${String(date.getDate()).padStart(2,'0')}`; }
$('#calendar-date').value=localDate(new Date());
$('#calendar-filter').onsubmit=e=>{e.preventDefault();loadCalendar().catch(e=>notify(e.message,true));};
async function loadCalendar(){
 const from=$('#calendar-date').value;
 const events=await api('/calendar?from='+encodeURIComponent(from));
 $('#calendar-grid').innerHTML=Array.from({length:7},(_,i)=>{
  const start=new Date(from+'T00:00:00');start.setDate(start.getDate()+i);const end=new Date(start);end.setDate(end.getDate()+1);
  const rows=events.filter(e=>new Date(e.STARTS_AT)<end&&new Date(e.ENDS_AT)>start);
  return `<article class="calendar-day"><h2>${escapeHtml(start.toLocaleDateString('es-PE',{weekday:'short',day:'numeric',month:'short'}))}</h2>${rows.map(e=>`<div class="calendar-event"><strong>${escapeHtml(e.CODE)} · ${escapeHtml(e.NAME)}</strong><small>${dateText(e.STARTS_AT)} → ${dateText(e.ENDS_AT)}</small>${statusPill(e.STATUS)}</div>`).join('')||'<p class="muted">Sin reservas en este día.</p>'}<button class="secondary" data-plan="${localDate(start)}">Consultar horario</button></article>`;
 }).join('');
}
async function loadAlerts(){
 const actor=user;
 const rows=await api('/alerts');
 if (actor!==user) return;
 $('#alerts-list').innerHTML=rows.map(r=>`<article class="alert-item">${statusPill(r.kind)}<p>${escapeHtml(r.message)}</p>${r.kind==='LISTA_ESPERA' ? `<button class="secondary" data-read="${r.id}">Marcar como leída</button>` : ''}</article>`).join('')||'<div class="empty">No tienes alertas por ahora.</div>';
}
async function loadRenewals(){
 const admin=user.ROLE==='ENCARGADO';const rows=await api(admin?'/admin/renewals':'/renewals');
 $('#renewals-list').innerHTML=rows.length?`<div class="table-wrap"><table><thead><tr><th>Equipo / préstamo</th><th>Fin solicitado</th><th>Estado</th><th>Decisión</th></tr></thead><tbody>${rows.map(r=>`<tr><td>${escapeHtml(r.CODE)} · #${r.RESERVATION_ID}</td><td>${dateText(r.REQUESTED_END)}</td><td>${statusPill(r.STATUS)}</td><td>${escapeHtml(r.DECISION_NOTE)}${admin&&r.STATUS==='PENDIENTE'?`<button data-decide-renew="${r.ID}" data-approve="true">Aprobar</button><button class="danger" data-decide-renew="${r.ID}" data-approve="false">Rechazar</button>`:''}</td></tr>`).join('')}</tbody></table></div>`:'<div class="empty">No hay renovaciones solicitadas.</div>';
}
function requestRenewal(id,end){
 openModal('Solicitar renovación',`<p>Fin actual: ${dateText(end)}</p><label>Nuevo fin<input type="datetime-local" name="end" required></label>`,async f=>api(`/reservations/${id}/renew`,Object.fromEntries(f)));
}
function decideRenewal(id,approve){
 openModal(approve?'Aprobar renovación':'Rechazar renovación','<label>Motivo de la decisión<textarea name="note" maxlength="500" required></textarea></label>',async f=>api(`/admin/renewals/${id}`,{approve,note:f.get('note')}));
}
async function equipmentHistory(id){
 const h=await api(`/admin/equipment/${id}/history`);
 $('#modal-title').textContent='Historial · '+h.equipment.CODE;
 $('#modal-form').innerHTML=`<h3>Préstamos y devoluciones</h3>${h.loans.map(r=>`<p>#${r.ID} · ${escapeHtml(r.student_name||r.STUDENT_NAME)} · ${statusPill(r.STATUS)}<small>${dateText(r.STARTS_AT)} → ${dateText(r.ENDS_AT)}</small><small>${escapeHtml(r.INITIAL_CONDITION)} ${escapeHtml(r.FINAL_CONDITION)}</small></p>`).join('')||'<p>Sin préstamos.</p>'}<h3>Incidencias</h3>${h.incidents.map(t=>`<p>${escapeHtml(t.TITLE)} · ${statusPill(t.STATUS)}<small>${escapeHtml(t.RESOLUTION)}</small></p>`).join('')||'<p>Sin incidencias.</p>'}`;
 $('#modal-form').onsubmit=e=>e.preventDefault();$('#modal').showModal();
}
document.addEventListener('click',event=>{
 const b=event.target.closest('button');if(!b)return;
 if(b.dataset.renew)requestRenewal(Number(b.dataset.renew),b.dataset.end);
 if(b.dataset.decideRenew)decideRenewal(Number(b.dataset.decideRenew),b.dataset.approve==='true');
 if(b.dataset.history)equipmentHistory(Number(b.dataset.history)).catch(e=>notify(e.message,true));
 if(b.dataset.plan){showView('catalog').then(()=>{const f=$('#availability');f.elements.start.value=b.dataset.plan+'T09:00';f.elements.end.value=b.dataset.plan+'T10:00';return loadEquipment(true);}).catch(e=>notify(e.message,true));}
});

function waitPath(actor) {
    return actor.ROLE === 'ENCARGADO' ? '/admin/waitlist/entries' : '/waitlist/entries';
}

async function loadWaitlist() {
    const actor = user;
    const list = $('#waitlist-rows');
    list.replaceChildren();
    const rows = await api(waitPath(actor));
    if (actor !== user) return;
    list.innerHTML = rows.map(row => {
        const active = row.status === 'ACTIVA';
        const admin = actor.ROLE === 'ENCARGADO';
        const identity = admin ? `<p class="wait-owner">${escapeHtml(row.student_name)} · ${escapeHtml(row.username)}</p>` : '';
        const convert = admin ? `<button data-convert="${row.id}">Convertir en reserva</button>` : '';
        return `<article class="alert-item wait-entry" data-entry="${row.id}">
            <div><small>${escapeHtml(row.code)} · Inscripción ${dateText(row.created_at)}</small>
            <h2>${escapeHtml(row.name)}</h2>${identity}
            <p>${dateText(row.starts_at)} – ${dateText(row.ends_at)}</p>
            ${statusPill(row.status)} ${active ? `<strong>Turno ${row.position}</strong>` : ''}</div>
            ${active ? `<div class="wait-actions">${convert}<button class="danger" data-wait-cancel="${row.id}">Cancelar entrada</button></div>` : ''}
        </article>`;
    }).join('') || '<div class="empty">Aún no tienes entradas. Consulta un horario en Equipos y disponibilidad.</div>';
}

async function waitAction(button) {
    const {join, start, end, waitCancel, read, convert} = button.dataset;
    const actor = user;
    button.disabled = true;
    try {
        if (join) {
            const interval = new FormData($('#availability'));
            if (start !== interval.get('start') || end !== interval.get('end')) {
                throw new Error('El horario cambió. Consulta la disponibilidad antes de inscribirte.');
            }
            await api('/waitlist/entries', {equipment_id:Number(join), starts_at:start, ends_at:end});
            notify('Inscripción guardada. Consulta tu turno en Mi lista de espera.');
        } else if (convert) {
            const result = await api(waitPath(actor) + '/' + convert + '/convert', {});
            notify('Reserva #' + result.reservation_id + ' creada. Pendiente de aprobación.');
        } else if (read) {
            await api('/waitlist/notifications/' + read + '/read', {});
            notify('Alerta marcada como leída.');
        } else {
            await api(waitPath(actor) + '/' + waitCancel + '/cancel', {});
            notify('Entrada cancelada.');
        }
    } catch (error) {
        notify(error.message, true);
    } finally {
        button.disabled = false;
        if (actor === user) {
            if (join && $('#availability').checkValidity()) await loadEquipment(true);
            if (read) await loadAlerts();
            if (waitCancel || convert) await loadWaitlist();
        }
    }
}

document.addEventListener('click', event => {
    const action = event.target.closest('[data-join],[data-wait-cancel],[data-read],[data-convert]');
    if (action && !action.disabled) waitAction(action).catch(error => notify(error.message, true));
});
