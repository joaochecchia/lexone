import { api } from "@/lib/api";
import { Escritorio } from "@/types/escritorio";
import { ApiResponse } from "@/types/apiResponse";

const normalizeEscritorio = (body: any): Escritorio => ({
  id: body?.id,
  nome: body?.nome ?? body?.nomeEscritorio,
  cnpj: body?.cnpj,
  telefone: body?.telefone,
  emailContato: body?.emailContato,
});

export const getAllEscritorios = async (): Promise<Escritorio[]> => {
  const response = await api.get<ApiResponse<any[]>>("/escritorio/getAll");
  return (response.data.Body ?? []).map(normalizeEscritorio);
};

export const createEscritorio = async (data: {
  nome: string;
  cnpj: string;
  telefone: string;
  emailContato: string;
}): Promise<Escritorio> => {
  const response = await api.post<ApiResponse<any>>("/escritorio", data);
  return normalizeEscritorio(response.data.Body);
};

export const updateEscritorio = async (
  id: number,
  data: Partial<{ nome: string; cnpj: string; telefone: string; emailContato: string }>
): Promise<Escritorio> => {
  const response = await api.put<ApiResponse<any>>(`/escritorio/${id}`, data);
  return normalizeEscritorio(response.data.Body);
};

export const deleteEscritorio = async (id: number): Promise<void> => {
  await api.delete(`/escritorio/${id}`);
};
