import React, { useEffect, useState } from 'react';
import { Plus, Edit, Trash2, RefreshCw } from 'lucide-react';
import toast from 'react-hot-toast';
import api from '../../services/api';
import DataTable from '../../components/shared/DataTable';
import StatusBadge from '../../components/shared/StatusBadge';
import FilterTabs from '../../components/shared/FilterTabs';
import ConfirmDialog from '../../components/shared/ConfirmDialog';
import { useLookups } from '../../hooks/useLookups';

// All inventory types the search/booking pages understand.
const TYPES = ['FLIGHT', 'HOTEL', 'BUS', 'TRAIN', 'TRANSPORT'];
// Only the values in inventory-service Inventory.Status — saving anything else throws.
const STATUSES = ['AVAILABLE', 'SOLD_OUT', 'DISCONTINUED'];
const FLIGHT_CLASSES = ['Economy', 'Premium Economy', 'Business', 'First'];

// Numeric detail keys (parsed to numbers on save) and list keys (split to arrays on save).
const NUMBER_KEYS = new Set(['stops', 'starRating', 'capacity']);
const LIST_KEYS = new Set(['amenities', 'includes']);
const BOOL_KEYS = new Set(['cancellable']);

// Labeled fields per type — keys map 1:1 to what FlightCard/HotelCard/TransportCard and the
// FlightBookingPage/HotelBookingPage/BusBookingPage + inventoryFilter actually read.
const FIELD_DEFS = {
  FLIGHT: [
    { k: 'flightNumber', label: 'Flight Number', ph: 'e.g. AI-101' },
    { k: 'from', label: 'From (code)', ph: 'e.g. DEL' },
    { k: 'to', label: 'To (code)', ph: 'e.g. BOM' },
    { k: 'fromCity', label: 'From City', ph: 'e.g. Delhi' },
    { k: 'toCity', label: 'To City', ph: 'e.g. Mumbai' },
    { k: 'departure', label: 'Departure', ph: 'e.g. 09:00' },
    { k: 'arrival', label: 'Arrival', ph: 'e.g. 11:15' },
    { k: 'duration', label: 'Duration', ph: 'e.g. 2h 15m' },
    { k: 'class', label: 'Class', type: 'select', options: FLIGHT_CLASSES },
    { k: 'baggage', label: 'Baggage', ph: 'e.g. 15kg' },
    { k: 'stops', label: 'Stops', type: 'number', ph: '0' },
  ],
  HOTEL: [
    { k: 'city', label: 'City', ph: 'e.g. Mumbai' },
    { k: 'area', label: 'Area', ph: 'e.g. Bandra' },
    { k: 'starRating', label: 'Star Rating (1-5)', type: 'number', ph: '5' },
    { k: 'roomType', label: 'Room Type', ph: 'e.g. Deluxe' },
    { k: 'amenities', label: 'Amenities (comma-separated)', ph: 'WiFi, Pool, Gym' },
    { k: 'cancellable', label: 'Free cancellation', type: 'checkbox' },
  ],
  ROUTE: [ // BUS / TRAIN / TRANSPORT share these
    { k: 'from', label: 'From (code/city)', ph: 'e.g. PNQ' },
    { k: 'to', label: 'To (code/city)', ph: 'e.g. HYD' },
    { k: 'departure', label: 'Departure', ph: 'e.g. 20:30' },
    { k: 'arrival', label: 'Arrival', ph: 'e.g. 07:30' },
    { k: 'duration', label: 'Duration', ph: 'e.g. 11h' },
    { k: 'vehicle', label: 'Vehicle', ph: 'e.g. AC Sleeper' },
    { k: 'operator', label: 'Operator', ph: 'e.g. VRL Travels' },
    { k: 'capacity', label: 'Capacity (seats)', type: 'number', ph: 'e.g. 40' },
    { k: 'class', label: 'Class', ph: 'e.g. AC 2 Tier' },
    { k: 'includes', label: 'Includes (comma-separated)', ph: 'Driver, Fuel, Tolls' },
  ],
};

const fieldsFor = (type) =>
  type === 'FLIGHT' ? FIELD_DEFS.FLIGHT : type === 'HOTEL' ? FIELD_DEFS.HOTEL : FIELD_DEFS.ROUTE;

// Empty detail state for a type (string '' for text/number, false for checkboxes).
const emptyDetails = (type) => {
  const d = {};
  fieldsFor(type).forEach(f => { d[f.k] = f.type === 'checkbox' ? false : ''; });
  return d;
};

// Serialize labeled fields -> clean details JSON object: numbers parsed, lists split to arrays,
// empty fields dropped — matching the shape the seed data uses.
const buildDetails = (type, details) => {
  const out = {};
  fieldsFor(type).forEach(f => {
    let v = details[f.k];
    if (BOOL_KEYS.has(f.k)) { out[f.k] = !!v; return; } // keep explicit true/false
    if (v == null) return;
    if (typeof v === 'string') v = v.trim();
    if (v === '') return;
    if (NUMBER_KEYS.has(f.k)) { const n = Number(v); if (!Number.isNaN(n)) out[f.k] = n; return; }
    if (LIST_KEYS.has(f.k)) {
      const arr = String(v).split(',').map(s => s.trim()).filter(Boolean);
      if (arr.length) out[f.k] = arr;
      return;
    }
    out[f.k] = v;
  });
  return out;
};

// Auto-build the listing name from route details (hotels keep their free-text name).
const buildName = (type, details, partnerName) => {
  const from = (details.from || '').trim();
  const to = (details.to || '').trim();
  const dep = (details.departure || '').trim();
  if (type === 'FLIGHT') {
    return [partnerName, from && to ? `${from}-${to}` : '', dep].filter(Boolean).join(' ').trim();
  }
  if (type === 'TRAIN') {
    const tag = (details.class || details.operator || '').trim();
    return `Train: ${from || '?'} → ${to || '?'}${tag ? ` (${tag})` : ''}`;
  }
  if (type === 'BUS') {
    const tag = (details.vehicle || details.operator || '').trim();
    return `Bus: ${from || '?'} → ${to || '?'}${tag ? ` (${tag})` : ''}`;
  }
  if (type === 'TRANSPORT') {
    const veh = (details.vehicle || 'Transport').trim();
    return from && to ? `${veh}: ${from} → ${to}` : `${veh}${from || to ? ` ${from || to}` : ''}`.trim();
  }
  return '';
};

export default function InventoryPage() {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [filter, setFilter] = useState('ALL');
  const [showModal, setShowModal] = useState(false);
  const [editItem, setEditItem] = useState(null);
  const [form, setForm] = useState({ partnerId: '', itemType: 'FLIGHT', name: '', price: '', availability: 30, status: 'AVAILABLE' });
  const [details, setDetails] = useState(emptyDetails('FLIGHT'));
  const [nameTouched, setNameTouched] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const { partners, getPartnerName } = useLookups();

  const load = () => { setLoading(true); api.get('/inventories?page=0&size=500').then(r => setItems((r.data.content || r.data || []).sort((a, b) => (b.inventoryId || 0) - (a.inventoryId || 0)))).catch(() => toast.error('Failed')).finally(() => setLoading(false)); };
  useEffect(load, []);

  const filtered = filter === 'ALL' ? items : items.filter(i => i.itemType === filter);

  const columns = [
    { key: 'name', label: 'Name', accessor: 'name' },
    { key: 'itemType', label: 'Type', accessor: 'itemType' },
    { key: 'partner', label: 'Partner', render: r => getPartnerName(r.partnerId) },
    { key: 'price', label: 'Price', render: r => `₹${(r.price || 0).toLocaleString()}` },
    { key: 'availability', label: 'Avail.', accessor: 'availability' },
    { key: 'status', label: 'Status', render: r => <StatusBadge status={r.status} /> },
  ];

  // Recompute the auto-name unless the admin has manually edited it (hotels never auto-name).
  const autoName = (type, nextDetails, partnerId) => {
    if (type === 'HOTEL' || nameTouched) return undefined;
    return buildName(type, nextDetails, getPartnerName(partnerId));
  };

  const updateDetail = (key, value) => {
    setDetails(prev => {
      const next = { ...prev, [key]: value };
      const n = autoName(form.itemType, next, form.partnerId);
      if (n !== undefined) setForm(f => ({ ...f, name: n }));
      return next;
    });
  };

  const updatePartner = (partnerId) => {
    setForm(f => {
      const n = autoName(f.itemType, details, partnerId);
      return { ...f, partnerId, ...(n !== undefined ? { name: n } : {}) };
    });
  };

  const changeType = (type) => {
    const d = emptyDetails(type);
    setDetails(d);
    setNameTouched(false);
    setForm(f => ({ ...f, itemType: type, name: type === 'HOTEL' ? '' : buildName(type, d, getPartnerName(f.partnerId)) }));
  };

  const regenerateName = () => {
    setNameTouched(false);
    setForm(f => ({ ...f, name: buildName(f.itemType, details, getPartnerName(f.partnerId)) }));
  };

  const openAdd = () => {
    setEditItem(null);
    setNameTouched(false);
    setDetails(emptyDetails('FLIGHT'));
    setForm({ partnerId: partners[0]?.partnerId || '', itemType: 'FLIGHT', name: '', price: '', availability: 30, status: 'AVAILABLE' });
    setShowModal(true);
  };

  const openEdit = (inv) => {
    setEditItem(inv);
    let parsed = {};
    try { parsed = JSON.parse(inv.details || '{}') || {}; } catch { parsed = {}; }
    const d = emptyDetails(inv.itemType);
    fieldsFor(inv.itemType).forEach(f => {
      let v = parsed[f.k];
      if (v == null) return; // keep empty default
      if (LIST_KEYS.has(f.k) && Array.isArray(v)) v = v.join(', ');
      if (f.type === 'checkbox') v = !!v;
      d[f.k] = v;
    });
    setDetails(d);
    setNameTouched(true); // preserve the item's existing name
    setForm({
      partnerId: inv.partnerId,
      itemType: TYPES.includes(inv.itemType) ? inv.itemType : 'FLIGHT',
      name: inv.name || '',
      price: inv.price,
      availability: inv.availability,
      status: STATUSES.includes(inv.status) ? inv.status : 'AVAILABLE',
    });
    setShowModal(true);
  };

  const handleSave = async () => {
    const type = form.itemType;
    const detailsObj = buildDetails(type, details);

    // Guard: never allow an empty / route-less item that can't be found or rendered.
    if (!form.partnerId) { toast.error('Select a partner'); return; }
    if (type === 'HOTEL' && !detailsObj.city) { toast.error('City is required for hotels'); return; }
    if ((type === 'FLIGHT' || type === 'BUS' || type === 'TRAIN') && (!detailsObj.from || !detailsObj.to)) {
      toast.error('From and To are required'); return;
    }
    if (type === 'TRANSPORT' && !detailsObj.vehicle && !(detailsObj.from && detailsObj.to)) {
      toast.error('Add a vehicle or a From/To route'); return;
    }
    if (!form.name?.trim()) { toast.error('Name is required'); return; }
    if (!form.price || Number(form.price) <= 0) { toast.error('Enter a valid price'); return; }

    const payload = {
      partnerId: Number(form.partnerId),
      itemType: type,
      name: form.name.trim(),
      price: Number(form.price),
      availability: Number(form.availability),
      status: form.status,
      details: JSON.stringify(detailsObj),
    };
    try {
      if (editItem) { await api.put(`/inventories/${editItem.inventoryId}`, payload); toast.success('Updated'); }
      else { await api.post('/inventories', payload); toast.success('Created'); }
      setShowModal(false); load();
    } catch (e) { toast.error(e.response?.data?.message || 'Failed'); }
  };

  const handleDelete = async () => {
    try { await api.delete(`/inventories/${deleteTarget.inventoryId}`); toast.success('Deleted'); setDeleteTarget(null); load(); }
    catch { toast.error('Failed'); setDeleteTarget(null); }
  };

  const detailFields = fieldsFor(form.itemType);

  return (
    <div>
      <div className="d-flex align-items-center justify-content-between mb-4">
        <h4 className="fw-bold mb-0">Inventory Management</h4>
        <button className="btn btn-accent btn-sm d-flex align-items-center gap-1" onClick={openAdd}><Plus size={14}/> Add Inventory</button>
      </div>
      <FilterTabs tabs={[{key:'ALL',label:'All'},{key:'FLIGHT',label:'Flights'},{key:'HOTEL',label:'Hotels'},{key:'TRAIN',label:'Trains'},{key:'BUS',label:'Buses'},{key:'TRANSPORT',label:'Transport'}]} active={filter} onChange={setFilter} />
      <div className="t-card p-3">
        <DataTable columns={columns} data={filtered} loading={loading}
          actions={row => (
            <div className="d-flex gap-1">
              <button className="btn btn-sm btn-light" onClick={() => openEdit(row)}><Edit size={13}/></button>
              <button className="btn btn-sm btn-light text-danger" onClick={() => setDeleteTarget(row)}><Trash2 size={13}/></button>
            </div>
          )} />
      </div>
      {showModal && (
        <>
          <div className="modal-backdrop show" style={{zIndex:1050}} onClick={() => setShowModal(false)}/>
          <div className="modal show d-block" style={{zIndex:1055}}>
            <div className="modal-dialog modal-lg modal-dialog-centered" onClick={e => e.stopPropagation()}>
              <div className="modal-content border-0 shadow">
                <div className="modal-header"><h6 className="modal-title fw-bold">{editItem ? 'Edit' : 'Add'} Inventory</h6><button className="btn-close" onClick={() => setShowModal(false)}/></div>
                <div className="modal-body">
                  <div className="row g-2">
                    <div className="col-md-6 mb-2">
                      <label className="form-label small">Partner</label>
                      <select className="form-select form-select-sm" value={form.partnerId} onChange={e => updatePartner(+e.target.value)}>
                        <option value="">-- Select partner --</option>
                        {partners.map(p => <option key={p.partnerId} value={p.partnerId}>{p.name}</option>)}
                      </select>
                    </div>
                    <div className="col-md-6 mb-2">
                      <label className="form-label small">Type</label>
                      <select className="form-select form-select-sm" value={form.itemType} onChange={e => changeType(e.target.value)}>
                        {TYPES.map(t => <option key={t} value={t}>{t}</option>)}
                      </select>
                    </div>

                    <div className="col-12 mb-2">
                      <label className="form-label small d-flex align-items-center justify-content-between">
                        <span>Name {form.itemType !== 'HOTEL' && <span className="text-muted">(auto-built from route)</span>}</span>
                        {form.itemType !== 'HOTEL' && (
                          <button type="button" className="btn btn-link btn-sm p-0 d-flex align-items-center gap-1" onClick={regenerateName}>
                            <RefreshCw size={12}/> Auto-name from details
                          </button>
                        )}
                      </label>
                      <input className="form-control form-control-sm" value={form.name}
                        placeholder={form.itemType === 'HOTEL' ? 'e.g. Taj Palace, Mumbai' : 'Auto-built — edit to override'}
                        onChange={e => { setNameTouched(true); setForm({ ...form, name: e.target.value }); }} />
                    </div>

                    <div className="col-md-4 mb-2"><label className="form-label small">Price (₹)</label><input type="number" className="form-control form-control-sm" value={form.price} onChange={e => setForm({...form, price: e.target.value})}/></div>
                    <div className="col-md-4 mb-2"><label className="form-label small">Availability</label><input type="number" className="form-control form-control-sm" value={form.availability} onChange={e => setForm({...form, availability: e.target.value})}/></div>
                    <div className="col-md-4 mb-2">
                      <label className="form-label small">Status</label>
                      <select className="form-select form-select-sm" value={form.status} onChange={e => setForm({...form, status: e.target.value})}>
                        {STATUSES.map(s => <option key={s} value={s}>{s}</option>)}
                      </select>
                    </div>

                    <div className="col-12"><hr className="my-2"/><div className="small fw-semibold text-muted mb-1">{form.itemType} details</div></div>

                    {detailFields.map(f => (
                      <div className={f.type === 'checkbox' ? 'col-12 mb-2' : 'col-md-4 mb-2'} key={f.k}>
                        {f.type === 'checkbox' ? (
                          <label className="d-flex align-items-center gap-2 small mt-2">
                            <input type="checkbox" className="form-check-input" checked={!!details[f.k]} onChange={e => updateDetail(f.k, e.target.checked)} />
                            {f.label}
                          </label>
                        ) : f.type === 'select' ? (
                          <>
                            <label className="form-label small">{f.label}</label>
                            <select className="form-select form-select-sm" value={details[f.k] ?? ''} onChange={e => updateDetail(f.k, e.target.value)}>
                              <option value="">-- Select --</option>
                              {f.options.map(o => <option key={o} value={o}>{o}</option>)}
                            </select>
                          </>
                        ) : (
                          <>
                            <label className="form-label small">{f.label}</label>
                            <input type={f.type === 'number' ? 'number' : 'text'} className="form-control form-control-sm"
                              placeholder={f.ph} value={details[f.k] ?? ''} onChange={e => updateDetail(f.k, e.target.value)} />
                          </>
                        )}
                      </div>
                    ))}
                  </div>
                </div>
                <div className="modal-footer"><button className="btn btn-light btn-sm" onClick={() => setShowModal(false)}>Cancel</button><button className="btn btn-primary btn-sm" onClick={handleSave}>Save</button></div>
              </div>
            </div>
          </div>
        </>
      )}
      <ConfirmDialog open={!!deleteTarget} title="Delete Inventory" message={`Delete "${deleteTarget?.name}"?`} onConfirm={handleDelete} onCancel={() => setDeleteTarget(null)} confirmLabel="Delete" danger />
    </div>
  );
}
