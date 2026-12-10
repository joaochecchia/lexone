import { api } from "@/lib/api";
import { ApiResponse } from "@/types/apiResponse";

export interface Admin {
  id: number;
  usuarioId: number;
  email: string;
  nome: string;
  ativo: boolean;
}

const normalizeAdmin = (body: any): Admin => ({
  id: body?.adminId ?? body?.id,
  usuarioId: body?.usuarioId,
  nome: body?.nome,
  email: body?.email,
  ativo: body?.ativo,
});

export const getAdmin = async (): Promise<Admin | null> => {
  const response = await api.get<ApiResponse<any>>("/admin/me");
  return normalizeAdmin(response.data.Body);
};

export const updateAdmin = async (
  id: number,
  data: Partial<{ nome: string; email: string }>
): Promise<Admin> => {
  const response = await api.put<ApiResponse<any>>(`/admin/${id}`, data);
  return normalizeAdmin(response.data.Body);
};

export const updateMeuAdmin = async (
  data: Partial<{ nome: string; email: string }>
): Promise<Admin> => {
  const response = await api.put<ApiResponse<any>>("/admin/me", data);
  return normalizeAdmin(response.data.Body);
};

export const getAllAdmins = async (): Promise<Admin[]> => {
  const response = await api.get<ApiResponse<any[]>>("/admin/getAll");
  return (response.data.Body ?? []).map(normalizeAdmin);
};

export const createAdmin = async (data: {
  email: string;
  senha: string;
  nome: string;
}): Promise<Admin> => {
  const response = await api.post<ApiResponse<any>>("/admin", data);
  return normalizeAdmin(response.data.Body);
};

export const deleteAdmin = async (id: number): Promise<void> => {
  await api.delete(`/admin/${id}`);
};
