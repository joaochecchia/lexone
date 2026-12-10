import { useEffect, useState } from "react";
import { Layout } from "@/components/Layout";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import {
  Table, TableBody, TableCell, TableHead, TableHeader, TableRow,
} from "@/components/ui/table";
import {
  Dialog, DialogContent, DialogHeader, DialogTitle, DialogFooter,
} from "@/components/ui/dialog";
import {
  AlertDialog, AlertDialogAction, AlertDialogCancel, AlertDialogContent,
  AlertDialogDescription, AlertDialogFooter, AlertDialogHeader, AlertDialogTitle,
} from "@/components/ui/alert-dialog";
import {
  Select, SelectContent, SelectItem, SelectTrigger, SelectValue,
} from "@/components/ui/select";
import { Pencil, Trash2, Plus } from "lucide-react";
import { toast } from "sonner";
import { Dono } from "@/types/dono";
import { Escritorio } from "@/types/escritorio";
import { getAllDonos, createDono, updateDono, deleteDono } from "@/services/donoService";
import { getAllEscritorios } from "@/services/escritorioService";

const emptyForm = { nome: "", email: "", senha: "", telefone: "", escritorioId: "" };

const formatTelefone = (value: string) => {
  const digits = value.replace(/\D/g, "").slice(0, 11);
  if (!digits.length) return "";
  if (digits.length <= 2) return `(${digits}`;
  if (digits.length <= 7) return `(${digits.slice(0, 2)}) ${digits.slice(2)}`;
  return `(${digits.slice(0, 2)}) ${digits.slice(2, 7)}-${digits.slice(7)}`;
};

export default function Donos() {
  const [donos, setDonos] = useState<Dono[]>([]);
  const [escritorios, setEscritorios] = useState<Escritorio[]>([]);
  const [loading, setLoading] = useState(true);
  const [dialogOpen, setDialogOpen] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<Dono | null>(null);
  const [editing, setEditing] = useState<Dono | null>(null);
  const [form, setForm] = useState(emptyForm);
  const [saving, setSaving] = useState(false);
  const [formErrors, setFormErrors] = useState<Record<string, string>>({});

  const fetchData = async () => {
    try {
      const [donosData, escritoriosData] = await Promise.all([
        getAllDonos(),
        getAllEscritorios(),
      ]);
      setDonos(donosData);
      setEscritorios(escritoriosData);
    } catch {
      toast.error("Erro ao carregar dados");
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchData();
  }, []);

  const escritorioNome = (id: number) =>
    escritorios.find((e) => e.id === id)?.nome ?? String(id);

  const openNew = () => {
    setEditing(null);
    setForm(emptyForm);
    setFormErrors({});
    setDialogOpen(true);
  };

  const openEdit = (d: Dono) => {
    setEditing(d);
    setForm({
      nome: d.nome,
      email: d.email,
      senha: "",
      telefone: formatTelefone(d.telefone ?? ""),
      escritorioId: String(d.escritorioId),
    });
    setFormErrors({});
    setDialogOpen(true);
  };

  const setField = (field: keyof typeof emptyForm, value: string) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    if (formErrors[field]) setFormErrors((prev) => ({ ...prev, [field]: "" }));
  };

  const handleSave = async () => {
    if (!form.nome || !form.email || !form.escritorioId || (!editing && !form.senha)) {
      toast.error("Preencha os campos obrigatórios");
      return;
    }
    setSaving(true);
    try {
      if (editing) {
        await updateDono(editing.id, { nome: form.nome, email: form.email, telefone: form.telefone });
        toast.success("Dono atualizado");
      } else {
        await createDono({
          nome: form.nome,
          email: form.email,
          senha: form.senha,
          telefone: form.telefone,
          escritorioId: Number(form.escritorioId),
        });
        toast.success("Dono criado");
      }
      setDialogOpen(false);
      fetchData();
    } catch (err) {
      const data = (err as any)?.response?.data;
      if (data?.field) {
        setFormErrors({ [data.field]: data.error });
      } else if (data?.fields) {
        setFormErrors(data.fields);
      } else {
        toast.error("Erro ao salvar dono");
      }
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    try {
      await deleteDono(deleteTarget.id);
      toast.success("Dono removido");
      setDeleteTarget(null);
      fetchData();
    } catch {
      toast.error("Erro ao remover dono");
    }
  };

  return (
    <Layout>
      <div className="space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h1 className="text-3xl font-bold mb-1">Donos</h1>
            <p className="text-muted-foreground">Gerencie os donos de escritórios</p>
          </div>
          <Button onClick={openNew}>
            <Plus size={16} className="mr-2" /> Novo Dono
          </Button>
        </div>

        {loading ? (
          <p className="text-muted-foreground">Carregando...</p>
        ) : (
          <div className="rounded-md border">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Nome</TableHead>
                  <TableHead>E-mail</TableHead>
                  <TableHead>Telefone</TableHead>
                  <TableHead>Escritório</TableHead>
                  <TableHead className="w-24">Ações</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {donos.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={5} className="text-center text-muted-foreground py-8">
                      Nenhum dono cadastrado
                    </TableCell>
                  </TableRow>
                ) : (
                  donos.map((d) => (
                    <TableRow key={d.id}>
                      <TableCell className="font-medium">{d.nome}</TableCell>
                      <TableCell>{d.email}</TableCell>
                      <TableCell>{d.telefone}</TableCell>
                      <TableCell>{escritorioNome(d.escritorioId)}</TableCell>
                      <TableCell>
                        <div className="flex gap-1">
                          <Button variant="ghost" size="icon" onClick={() => openEdit(d)}>
                            <Pencil size={16} />
                          </Button>
                          <Button variant="ghost" size="icon" onClick={() => setDeleteTarget(d)}>
                            <Trash2 size={16} className="text-destructive" />
                          </Button>
                        </div>
                      </TableCell>
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </div>
        )}
      </div>

      <Dialog open={dialogOpen} onOpenChange={(o) => { setDialogOpen(o); if (!o) setFormErrors({}); }}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{editing ? "Editar Dono" : "Novo Dono"}</DialogTitle>
          </DialogHeader>
          <div className="space-y-4 py-2">
            <div className="space-y-1">
              <Label>Nome *</Label>
              <Input value={form.nome} onChange={(e) => setField("nome", e.target.value)} />
            </div>
            <div className="space-y-1">
              <Label>E-mail *</Label>
              <Input
                type="email"
                value={form.email}
                onChange={(e) => setField("email", e.target.value)}
                className={formErrors.email ? "border-destructive" : ""}
              />
              {formErrors.email && <p className="text-sm text-destructive">{formErrors.email}</p>}
            </div>
            {!editing && (
              <div className="space-y-1">
                <Label>Senha *</Label>
                <Input type="password" value={form.senha} onChange={(e) => setField("senha", e.target.value)} />
              </div>
            )}
            <div className="space-y-1">
              <Label>Telefone</Label>
              <Input
                value={form.telefone}
                onChange={(e) => setField("telefone", formatTelefone(e.target.value))}
                placeholder="(11) 99999-9999"
                className={formErrors.telefone ? "border-destructive" : ""}
              />
              {formErrors.telefone && <p className="text-sm text-destructive">{formErrors.telefone}</p>}
            </div>
            <div className="space-y-1">
              <Label>Escritório *</Label>
              <Select
                value={form.escritorioId}
                onValueChange={(v) => setField("escritorioId", v)}
                disabled={!!editing}
              >
                <SelectTrigger>
                  <SelectValue placeholder="Selecione..." />
                </SelectTrigger>
                <SelectContent>
                  {escritorios.map((e) => (
                    <SelectItem key={e.id} value={String(e.id)}>
                      {e.nome}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDialogOpen(false)}>Cancelar</Button>
            <Button onClick={handleSave} disabled={saving}>
              {saving ? "Salvando..." : "Salvar"}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <AlertDialog open={!!deleteTarget} onOpenChange={(o) => !o && setDeleteTarget(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Excluir dono?</AlertDialogTitle>
            <AlertDialogDescription>
              O dono "{deleteTarget?.nome}" será removido permanentemente.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancelar</AlertDialogCancel>
            <AlertDialogAction onClick={handleDelete} className="bg-destructive text-destructive-foreground hover:bg-destructive/90">
              Excluir
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </Layout>
  );
}
